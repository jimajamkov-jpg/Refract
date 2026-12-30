package app.refract.vpn;
import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import org.json.*;
import libv2ray.*;
import java.util.concurrent.*;
import java.util.*;

public class Tunnel extends VpnService {
    static volatile int state;
    static volatile java.net.InetSocketAddress peer;
    static volatile String status="",name="";
    static volatile long since;
    static volatile boolean initialized;
    final ExecutorService queue=Executors.newSingleThreadExecutor();
    Notification.Builder notice;CoreController core;
    ParcelFileDescriptor tun;
    volatile boolean cancelled;
    static volatile long rate,down,up,totalBytes;
    long lastRx,lastTx;
    static volatile List<TileProfile> pool=Collections.emptyList();
    List<TileProfile> sessionPool;long lastTime;int failures,checks;
    final ScheduledExecutorService clock=Executors.newSingleThreadScheduledExecutor();
    void changed(){RefractTile.changed();try{Controls.render(this);}catch(Exception ignored){}}
    long rx(){return Math.max(0,android.net.TrafficStats.getUidRxBytes(android.os.Process.myUid()));}
    long tx(){return Math.max(0,android.net.TrafficStats.getUidTxBytes(android.os.Process.myUid()));}
    void sample(){
        long now=SystemClock.elapsedRealtime(),r=rx(),t=tx(),dt=Math.max(1,now-lastTime);
        long received=Math.max(0,r-lastRx),sent=Math.max(0,t-lastTx),diff=received+sent;
        down=received*1000/dt;up=sent*1000/dt;rate=down+up;totalBytes+=diff;
        lastRx=r;lastTx=t;lastTime=now;
        if(diff>0){
            String key="traffic"+new java.text.SimpleDateFormat("yyyyMMdd",Locale.US).format(new Date());
            SharedPreferences p=Controls.prefs(this);p.edit().putLong(key,p.getLong(key,0)+diff).apply();
        }
    }
    void watch(Intent i){
        if(cancelled)return;
        sample();
        if(sessionPool.size()<2||++checks%12!=0||!Controls.prefs(this).getBoolean("fail",false))return;
        try{if(core.getIsRunning()&&QuickTools.measure(peer,true)>0){failures=0;return;}}catch(Exception ignored){}
        if(++failures<2)return;
        List<TileProfile> choices=sessionPool;
        String config=null,title=null;
        int mtu=i.getIntExtra("mtu",1500);
        for(TileProfile t:choices){
            if(cancelled)return;
            try{
                if(Routes.excluded(t.name,t.link,t.group,Controls.prefs(this).getStringSet("noPilot",Collections.emptySet())))continue;
                String next=Profile.config(t.link,mtu,false);
                if(TileProfile.needsConfirmation(next)||QuickTools.endpoint(next).equals(peer))continue;
                QuickTools.measure(QuickTools.endpoint(next),true);
                config=next;title=t.name;break;
            }catch(Exception ignored){}
        }
        if(config==null||cancelled)return;
        String cfg=config,label=title;
        try{queue.execute(()->{
            if(cancelled)return;
            try{
                state=1;changed();core.stopLoop();
                core=controller();core.startLoop(cfg,tun.getFd());
                if(!core.getIsRunning())throw new IllegalStateException();
                peer=QuickTools.endpoint(cfg);name=Controls.prefs(this).getBoolean("hide",false)?"Refract":label;
                startForeground(23,notice.setContentText(name).build());failures=0;if(!cancelled){state=2;changed();}
            }catch(Throwable e){status="Переключение не удалось";end();}
        });}catch(RejectedExecutionException ignored){}
    }
    CoreController controller(){return Libv2ray.newCoreController(new CoreCallbackHandler(){
        public long startup(){return 0;} public long shutdown(){return 0;} public long onEmitStatus(long n,String s){return 0;}
    });}
    public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null||"stop".equals(intent.getAction())){end();return START_NOT_STICKY;}
        if(state!=0)return START_NOT_STICKY;
        sessionPool=pool;state=1;changed();status="";name=intent.getStringExtra("name");
        NotificationManager m=getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("vpn","VPN",NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Tunnel.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        notice=new Notification.Builder(this,"vpn").setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Refract · VPN").setContentText(name).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE))
            .addAction(new Notification.Action.Builder(null,"Отключить",stop).build());startForeground(23,notice.build());
        queue.execute(()->{
            String stage="Go";
            try{
                if(!initialized){
                    go.Seq.setContext(getApplicationContext());
                    stage="Xray";Libv2ray.initCoreEnv(getFilesDir().getAbsolutePath(),"");
                    initialized=true;
                }
                stage="Профиль";int mtu=intent.getIntExtra("mtu",1500);
                if(sessionPool.isEmpty()&&Controls.prefs(this).getBoolean("rememberSub",false)){
                    try{
                        Book source=Book.read(Vault.get(Controls.prefs(this)),1);
                        List<TileProfile> list=new ArrayList<>();
                        for(int j=0;j<source.active.keys.size();j++)list.add(new TileProfile(source.active.keys.get(j),source.active.names.get(j),source.active.title));
                        sessionPool=list;
                    }catch(Exception ignored){}
                }
                boolean matches=false;
                for(TileProfile t:sessionPool)try{if(Profile.config(t.link,mtu,false).equals(intent.getStringExtra("config"))){matches=true;break;}}catch(Exception ignored){}
                if(!matches)sessionPool=Collections.emptyList();
                Builder b=new Builder().setSession("Refract").setMtu(mtu).setMetered(false)
                    .addAddress("172.19.0.1",30).addAddress("fd00:19::1",126)
                    .addRoute("0.0.0.0",0).addRoute("::",0).addDnsServer(intent.getStringExtra("dns"))
                    .addDisallowedApplication(getPackageName());
                stage="Маршруты";SharedPreferences routes=Controls.prefs(this);
                for(String pkg:Routes.bypass(routes.getStringSet("bypass",Collections.emptySet()),routes.getBoolean("ruDirect",true),routes.getStringSet("ruVpn",Collections.emptySet()))){
                    try{b.addDisallowedApplication(pkg);}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
                }
                stage="Ядро";core=controller();
                stage="VPN";tun=b.establish();
                if(tun==null)throw new IllegalStateException();
                peer=QuickTools.endpoint(intent.getStringExtra("config"));
                stage="Xray";core.startLoop(intent.getStringExtra("config"),tun.getFd());
                if(!core.getIsRunning())throw new IllegalStateException();
                since=SystemClock.elapsedRealtime();
                if(!cancelled){state=2;changed();lastTime=since;lastRx=rx();lastTx=tx();down=up=rate=totalBytes=0;
                    clock.scheduleWithFixedDelay(()->watch(intent),1,1,TimeUnit.SECONDS);}
            }catch(Throwable ex){Throwable root=ex;
                for(int j=0;j<6&&root.getCause()!=null;j++)root=root.getCause();
                String detail=root.getClass().getSimpleName();
                if(ex instanceof NoClassDefFoundError){
                    String classMsg=ex.getMessage();
                    if(classMsg!=null){java.util.regex.Matcher match=java.util.regex.Pattern.compile("(?:[a-zA-Z0-9_$]+[./])+([A-Za-z0-9_$]+)").matcher(classMsg);
                        if(match.find())detail="Нет класса "+match.group(1);}
                }
                status=stage+" · "+detail;end();}
        });
        return START_NOT_STICKY;
    }
    synchronized void end(){
        if(cancelled)return;
        cancelled=true;clock.shutdownNow();rate=0;state=3;changed();
        queue.execute(()->{
            try{if(core!=null)core.stopLoop();}catch(Throwable ignored){}
            try{if(tun!=null)tun.close();}catch(Exception ignored){}
            new Handler(getMainLooper()).post(()->{stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();peer=null;state=0;changed();});
        });
        queue.shutdown();
    }
    public void onRevoke(){end();}
    public void onDestroy(){end();super.onDestroy();}
}
