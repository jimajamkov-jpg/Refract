package app.refract.vpn;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.*;
import android.net.VpnService;
import java.util.*;
public class Controls extends AppWidgetProvider{
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("Main",0);}
 static void render(Context c){
  AppWidgetManager m=AppWidgetManager.getInstance(c);
  ComponentName component=new ComponentName(c,Controls.class);
  if(m.getAppWidgetIds(component).length==0)return;
  String pkg=c.getPackageName();
  RemoteViews v=new RemoteViews(pkg,c.getResources().getIdentifier("widget","layout",pkg));
  int id=c.getResources().getIdentifier("power","id",pkg);
  v.setTextViewText(id,new String[]{"OFF","…","ON","…"}[Tunnel.state]);
  v.setOnClickPendingIntent(id,PendingIntent.getBroadcast(c,9,new Intent(c,Controls.class).setAction("toggle"),PendingIntent.FLAG_IMMUTABLE));
  v.setOnClickPendingIntent(c.getResources().getIdentifier("open","id",pkg),PendingIntent.getActivity(c,8,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE));
  m.updateAppWidget(component,v);
 }
 public void onUpdate(Context c,AppWidgetManager m,int[] ids){render(c);}
 public void onReceive(Context c,Intent i){
  super.onReceive(c,i);
  boolean tap="toggle".equals(i.getAction());
  if(!tap&&!(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())&&prefs(c).getBoolean("boot",false)))return;
  if(tap&&Tunnel.state==2){c.startService(new Intent(c,Tunnel.class).setAction("stop"));return;}
  if(Tunnel.state!=0)return;
  PendingResult r=goAsync();new Thread(()->{try{start(c);}finally{r.finish();}}).start();
 }
 static void start(Context c){
  try{
   if(Tunnel.state!=0)return;
   SharedPreferences p=prefs(c);
   TileProfile t=RefractTile.current;
   if(t==null&&p.getBoolean("rememberSub",false))t=TileProfile.read(Vault.get(p));
   if(t==null||VpnService.prepare(c)!=null)throw new Exception();
   int mtu=p.getInt("mtu",1500);
   String cfg=Profile.config(t.link,mtu,false);
   if(TileProfile.needsConfirmation(cfg))throw new Exception();
   c.startForegroundService(new Intent(c,Tunnel.class).putExtra("config",cfg).putExtra("name",p.getBoolean("hide",false)?"Refract":t.name).putExtra("dns",TileProfile.DNS[p.getInt("resolver",0)]).putExtra("mtu",mtu));
  }catch(Exception e){new android.os.Handler(c.getMainLooper()).post(()->Toast.makeText(c,"Открой Refract и подключи сохранённый сервер вручную",1).show());}
 }
}
