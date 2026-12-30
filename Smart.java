package app.refract.vpn;
public class Smart extends android.accessibilityservice.AccessibilityService{
 long last=-15000;
 public void onInterrupt(){}
 protected void onServiceConnected(){watch();}
 void watch(){
  android.accessibilityservice.AccessibilityServiceInfo info=getServiceInfo();
  if(info==null)return;
  java.util.Set<String> apps=Controls.prefs(this).getStringSet("smart",java.util.Collections.emptySet());
  info.packageNames=apps.isEmpty()?new String[]{getPackageName()}:apps.toArray(new String[0]);setServiceInfo(info);
 }
 android.content.SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{if("smart".equals(k))watch();};
 public void onCreate(){super.onCreate();Controls.prefs(this).registerOnSharedPreferenceChangeListener(listener);}
 public void onDestroy(){Controls.prefs(this).unregisterOnSharedPreferenceChangeListener(listener);super.onDestroy();}
 public void onAccessibilityEvent(android.view.accessibility.AccessibilityEvent e){
  long now=android.os.SystemClock.elapsedRealtime();
  if(Tunnel.state==0&&now-last>15000&&Controls.prefs(this).getStringSet("smart",java.util.Collections.emptySet()).contains(String.valueOf(e.getPackageName()))){
   last=now;new Thread(()->Controls.start(this)).start();
  }
 }
}
