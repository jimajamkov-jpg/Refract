package app.refract.vpn;
import android.app.*;
import android.content.*;
import android.graphics.drawable.Icon;
import android.net.VpnService;
import android.os.*;
import android.service.quicksettings.*;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.concurrent.*;

public final class RefractTile extends TileService {
    private static WeakReference<RefractTile> listener=new WeakReference<>(null);
    private static final Handler ui=new Handler(Looper.getMainLooper());
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static boolean pending;
    private static long lastClick;
    static volatile TileProfile current;
    static void changed(){
        ui.post(()->{RefractTile live=listener.get();if(live!=null)live.render();});
    }
    static void offer(Main activity){
        try{
            ComponentName tile=new ComponentName(activity,RefractTile.class);
            int res=activity.getResources().getIdentifier("qs_refract","drawable",activity.getPackageName());
            activity.getSystemService(StatusBarManager.class).requestAddTileService(tile,"Refract",
                Icon.createWithResource(activity,res),activity.getMainExecutor(),code->{
                    boolean en=activity.getPreferences(0).getBoolean("en",false);
                    String msg=code==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED?(en?"Tile added":"Плитка добавлена"):
                        code==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED?(en?"Already added":"Плитка уже добавлена"):
                        (en?"Edit Quick Settings to add Refract":"Добавь Refract через карандаш в шторке");
                    Toast.makeText(activity,msg,Toast.LENGTH_LONG).show();
                });
        }catch(RuntimeException e){Toast.makeText(activity,"Шторка → карандаш → Refract",Toast.LENGTH_LONG).show();}
    }
    private SharedPreferences prefs(){return getSharedPreferences("Main",MODE_PRIVATE);}
    private String t(String ru,String en){return prefs().getBoolean("en",false)?en:ru;}
    private void render(){
        Tile tile=getQsTile();if(tile==null)return;
        int state=Tunnel.state;
        String subtitle=state==3?t("Отключение…","Stopping…"):state==2?t("Включён","On"):
            pending||state==1?t("Подключение…","Starting…"):t("Выключен","Off");
        tile.setLabel("Refract");tile.setSubtitle(subtitle);
        tile.setContentDescription("Refract VPN · "+subtitle);
        tile.setState(state==2?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);
        tile.updateTile();
    }
    @Override public void onStartListening(){super.onStartListening();listener=new WeakReference<>(this);render();}
    @Override public void onStopListening(){if(listener.get()==this)listener.clear();super.onStopListening();}
    @Override public void onClick(){
        super.onClick();
        if(isLocked())unlockAndRun(this::toggle);else toggle();
    }
    private void openMain(String message){
        Intent open=new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,71,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
        else startActivityAndCollapse(open);
        Toast.makeText(this,message,Toast.LENGTH_LONG).show();
    }
    private void toggle(){
        long now=SystemClock.elapsedRealtime();
        if(pending||Tunnel.state==1||Tunnel.state==3||now-lastClick<450)return;
        lastClick=now;
        if(Tunnel.state==2){
            try{startService(new Intent(this,Tunnel.class).setAction("stop"));}
            catch(RuntimeException denied){openMain(t("Отключи VPN в Refract","Stop VPN in Refract"));}
            return;
        }
        pending=true;changed();
        final SharedPreferences p=prefs();
        worker.execute(()->{
            Intent ready=null;
            String error=null;
            try{
                TileProfile selected=current;
                if(selected==null&&p.getBoolean("rememberSub",false))selected=TileProfile.read(Vault.get(p));
                if(selected==null)error=t("Выбери сервер в Refract","Select a server in Refract");
                else{
                    int mtu=p.getInt("mtu",1500);
                    String config=Profile.config(selected.link,mtu,false);
                    if(TileProfile.needsConfirmation(config))error=t("Подтверди подключение без TLS в Refract","Confirm non-TLS connection in Refract");
                    else ready=new Intent(this,Tunnel.class).putExtra("config",config)
                         .putExtra("name",p.getBoolean("hide",false)?"Refract":selected.name)
                         .putExtra("dns",TileProfile.DNS[p.getInt("resolver",0)]).putExtra("mtu",mtu);
                }
            }catch(Exception bad){error=t("Проверь выбранный сервер в Refract","Check selected server in Refract");}
            Intent start=ready;String reason=error;
            ui.post(()->{
                pending=false;
                try{
                    if(Tunnel.state!=0)return;
                    if(reason!=null){openMain(reason);return;}
                    if(VpnService.prepare(this)!=null){openMain(t("Нажми кнопку VPN и разреши подключение","Tap VPN to grant permission"));return;}
                    startForegroundService(start);
                }catch(RuntimeException denied){openMain(t("Запусти VPN из Refract","Start VPN from Refract"));}
                finally{changed();}
            });
        });
    }
}
