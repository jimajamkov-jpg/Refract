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
    CoreController core;
    ParcelFileDescriptor tun;
    volatile boolean cancelled;
    public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null||"stop".equals(intent.getAction())){end();return START_NOT_STICKY;}
        if(state!=0)return START_NOT_STICKY;
        state=1;RefractTile.changed();status="";name=intent.getStringExtra("name");
        NotificationManager m=getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("vpn","VPN",NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Tunnel.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        startForeground(23,new Notification.Builder(this,"vpn").setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Refract · VPN").setContentText(name).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE))
            .addAction(new Notification.Action.Builder(null,"Отключить",stop).build()).build());
        queue.execute(()->{
            try{
                if(!initialized){
                    go.Seq.setContext(getApplicationContext());
                    Libv2ray.initCoreEnv(getFilesDir().getAbsolutePath(),"");
                    initialized=true;
                }
                int mtu=intent.getIntExtra("mtu",1500);
                Builder b=new Builder().setSession("Refract").setMtu(mtu).setMetered(false)
                    .addAddress("172.19.0.1",30).addAddress("fd00:19::1",126)
                    .addRoute("0.0.0.0",0).addRoute("::",0).addDnsServer(intent.getStringExtra("dns"))
                    .addDisallowedApplication(getPackageName());
                core=Libv2ray.newCoreController(new CoreCallbackHandler(){
                    public long startup(){return 0;}
                    public long shutdown(){return 0;}
                    public long onEmitStatus(long n,String s){return 0;}
                });
                tun=b.establish();
                if(tun==null)throw new IllegalStateException();
                peer=QuickTools.endpoint(intent.getStringExtra("config"));
                core.startLoop(intent.getStringExtra("config"),tun.getFd());
                if(!core.getIsRunning())throw new IllegalStateException();
                since=SystemClock.elapsedRealtime();
                if(!cancelled){state=2;RefractTile.changed();}
            }catch(Throwable ex){status="Xray · "+ex.getClass().getSimpleName();end();}
        });
        return START_NOT_STICKY;
    }
    synchronized void end(){
        if(cancelled)return;
        cancelled=true;state=3;RefractTile.changed();
        queue.execute(()->{
            try{if(core!=null)core.stopLoop();}catch(Throwable ignored){}
            try{if(tun!=null)tun.close();}catch(Exception ignored){}
            new Handler(getMainLooper()).post(()->{stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();peer=null;state=0;RefractTile.changed();});
        });
        queue.shutdown();
    }
    public void onRevoke(){end();}
    public void onDestroy(){end();super.onDestroy();}
}
