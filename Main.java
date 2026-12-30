package app.refract.vpn;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.Toast;
import java.util.*;
import java.io.*;

public class Main extends Activity {
    Screen screen;
    SharedPreferences prefs;
    public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setNavigationBarColor(0);
        getWindow().setStatusBarColor(0);
        prefs=getPreferences(0);
        setContentView(screen=new Screen());screen.restore(); getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,screen::back);
        String uri=prefs.getString("photo","");
        if(!uri.isEmpty())load(Uri.parse(uri));else screen.loadWaves();
    }
    void load(Uri uri){
        int token=++screen.generation;
        new Thread(()->{
            try {
                Bitmap img=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)->{
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int n=Math.max(info.getSize().getWidth(),info.getSize().getHeight());
                    decoder.setTargetSampleSize(Math.max(1,(n+2399)/2400));
                });
                runOnUiThread(()->{
                    if(token!=screen.generation)return;
                    prefs.edit().putString("photo",uri.toString()).apply();
                    screen.stopFilm(true);screen.wave=null;screen.photo=img;screen.refresh();
                });
            }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Не удалось открыть фото",0).show());}
        }).start();
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==51||request==52){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null){
                Uri u=data.getData();if(request==52)screen.qr(u);
                else{try{getContentResolver().takePersistableUriPermission(u,1);}catch(Exception ignored){}
                prefs.edit().putString("video",u.toString()).apply();screen.video(u.toString());}
            }return;}
        if(request==22){if(result==RESULT_OK&&screen.launch!=null)startForegroundService(screen.launch);return;}
        if(request==23){if(result==RESULT_OK&&data!=null&&data.getData()!=null)screen.selectFont(data.getData());return;}
        if(result==RESULT_OK && data!=null && data.getData()!=null){
            Uri uri=data.getData();
            try{getContentResolver().takePersistableUriPermission(uri,1);}catch(Exception ignored){}
            load(uri);
        }
    }
    protected void onResume(){super.onResume();screen.resumed=true;screen.sensor();screen.video(prefs.getString("video",""));screen.postDelayed(screen.refreshTask,1600);}
    protected void onPause(){screen.resumed=false;screen.sensor();screen.stopFilm(false);screen.removeCallbacks(screen.refreshTask);super.onPause();}
    protected void onDestroy(){if(screen!=null){screen.atlas.shutdownNow();screen.decoder.shutdownNow();screen.disk.shutdown();screen.tests.shutdownNow();}super.onDestroy();}
    public void onBackPressed(){screen.back();}
    class Screen extends View {
        Paint p=new Paint(3);
        Bitmap photo,wall;
        BitmapShader bg;
        String code;
        RuntimeShader[] lenses=new RuntimeShader[24];
        int count,tab,pressed=-1,generation,node=0,theme=prefs.getInt("theme",2);
        boolean en=prefs.getBoolean("en",false),strong=prefs.getBoolean("strong",true),on,drag;
        float w,h,top,d,x0,y0,pos,active,push,hitT,hitB,alpha=1,fade;
        long last,start;
        int white=0xffffffff,soft=0xffc7dce4,mint=0xffa4ffe2;
        String[] nodes={"Frankfurt","Helsinki","Amsterdam"};
        int[] ping={32,48,57};
        int section,old,profile=prefs.getInt("client3",1),cursor;
        boolean buzz=prefs.getBoolean("buzz",true),motion=prefs.getBoolean("motion",true),busy;
        float transition=1;
        float[] grow=new float[40],velocity=new float[40];
        long until;int recent=-1;
        String[] clients={"Refract","Happ","INCY"};
        ArrayList<String> imported=new ArrayList<>();
        ArrayList<String> links=new ArrayList<>();
        java.net.URI pending;
        Intent launch;
        String[] dns=TileProfile.DNS;
        int resolver=prefs.getInt("resolver",0),mtu=prefs.getInt("mtu",1500);
        Typeface base=Typeface.create(Typeface.createFromAsset(getAssets(),"Inter.ttf"),550,false),face=base;
        File font=new File(getFilesDir(),"custom.ttf");
        void selectFont(Uri uri){
            File tmp=new File(getFilesDir(),"font.tmp");
            try(InputStream input=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(tmp)){
                byte[] buf=new byte[16384];int n;
                while((n=input.read(buf))!=-1){out.write(buf,0,n);if(tmp.length()>20000000)throw new IOException();}
                Typeface f=new Typeface.Builder(tmp).build();
                if(f==null||!tmp.renameTo(font))throw new IOException();
                face=f;invalidate();
            }catch(Exception e){tmp.delete();msg("TTF / OTF ?");}
        }
        boolean opt(String k){return prefs.getBoolean(k,false);}
        void flip(String k){prefs.edit().putBoolean(k,!opt(k)).apply();invalidate();}
        void toolsPage(int s,float a,float b,float c){
            if(s==13){
                group("VPN",a,3);toggle(11,a,"AutoPilot",opt("pilot"));toggle(12,a+gap,"Резервный сервер",opt("fail"));line(13,a+2*gap,"В обход VPN","Приложения",2);
                b+=gap;group("ЗАПУСК",b,3);line(14,b,"Smart Connect",""+set("smart").size(),2);toggle(15,b+gap,"После перезагрузки",opt("boot"));line(16,b+2*gap,"Ещё","Обои и данные",2);
            }else if(s==14){
                group("ОФОРМЛЕНИЕ",a,3);toggle(11,a,"Liquid Pulse",opt("pulse"));toggle(12,a+gap,"Параллакс",opt("tilt"));line(13,a+2*gap,"Видеообои",prefs.contains("video")?"Вкл":"Выбрать",2);
                b+=gap;group("СТЕКЛО",b,2);line(14,b,"Прозрачность",opacity+"%",2);line(15,b+gap,"Преломление",bend==0?"Авто":bend+" dp",2);
                line(16,b+2*gap+12,"Подписки и сеанс","",2);
            }else{
                group("ПОДПИСКИ",a,3);toggle(11,a,"Обновлять каждые 6 ч",opt("autoSub"));line(12,a+gap,"Импорт QR","Из фото",2);line(13,a+2*gap,"Избранное","",2);
                b+=gap;group("СЕАНС",b,3);line(14,b,"Трафик","7 дней",2);line(15,b+gap,"IP и карта","",2);line(16,b+gap*2,"Язык",en?"English":"Русский",2);
            }
        }
        Set<String> set(String k){return new HashSet<>(prefs.getStringSet(k,Collections.emptySet()));}
        void routing(){
            boolean enabled=prefs.getBoolean("ruDirect",true);
            dialog().setTitle("В обход VPN").setItems(new String[]{
                "Российские приложения  ·  "+(enabled?"Вкл":"Выкл"),
                "Изменить российский список",
                "Все приложения  ·  выбор вручную"
            },(d,i)->{
                if(i==0){prefs.edit().putBoolean("ruDirect",!enabled).apply();msg("Применится при следующем подключении");routing();}
                else apps(i==1?"ruList":"bypass");
            }).setNegativeButton("Готово",null).show();
        }
        void apps(String key){
            boolean ruList=key.equals("ruList"),direct=!key.equals("smart");
            boolean auto=ruList||prefs.getBoolean("ruDirect",true);
            Set<String> manual=set("bypass"),except=set("ruVpn");
            boolean smart=key.equals("smart");
            android.content.pm.PackageManager pm=getPackageManager();
            TreeMap<String,String> items=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for(android.content.pm.ResolveInfo a:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
                String pkg=a.activityInfo.packageName;
                if(!pkg.equals(getPackageName())&&(!ruList||Routes.RU.contains(pkg))&&!items.containsValue(pkg))items.put(a.loadLabel(pm)+(direct&&Routes.RU.contains(pkg)?"  ·  РФ":"")+"\n"+pkg,pkg);
            }
            String[] ids=items.values().toArray(new String[0]);Set<String> chosen=smart?set(key):Routes.bypass(manual,auto,except);
            if(ruList&&ids.length==0){msg("Нет совпадений. Используй ручной выбор");return;}
            boolean[] flags=new boolean[ids.length];for(int j=0;j<ids.length;j++)flags[j]=chosen.contains(ids[j]);
            boolean[] initial=flags.clone();
            dialog().setTitle(smart?"Запуск VPN при открытии":"Напрямую после переподключения").setMultiChoiceItems(items.keySet().toArray(new String[0]),flags,(v,j,val)->{if(val)chosen.add(ids[j]);else chosen.remove(ids[j]);})
            .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(v,j)->{
                if(smart)prefs.edit().putStringSet(key,chosen).apply();
                else{
                    for(int i=0;i<ids.length;i++){
                        String pkg=ids[i];
                        if(!ruList&&initial[i]==chosen.contains(pkg))continue;
                        if(auto&&Routes.RU.contains(pkg)){
                            manual.remove(pkg);
                            if(chosen.contains(pkg))except.remove(pkg);else except.add(pkg);
                        }else if(chosen.contains(pkg))manual.add(pkg);else manual.remove(pkg);
                    }
                    prefs.edit().putStringSet("bypass",manual).putStringSet("ruVpn",except).apply();
                    msg("Применится при следующем подключении");
                }
                invalidate();
                if(smart&&!chosen.isEmpty())dialog().setTitle("Smart Connect").setMessage("Для запуска VPN включи Refract Smart Connect в специальных возможностях. Сервис отслеживает открытие выбранных приложений без чтения текста. VPN останется включённым после выхода. Сохрани подписку и сначала подключись вручную.").setPositiveButton("Настройки",(f,n)->startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("Закрыть",null).show();
            }).show();
        }
        void toolsTap(int j){
            if(section==13){
                if(j==0)flip("pilot");if(j==1)flip("fail");if(j==2)routing();if(j==3)apps("smart");
                if(j==4){if(!remember&&!opt("boot"))msg("Включи сохранение подписки в Управлении");else flip("boot");}
                if(j==5)open(14);
            }else if(section==14){
                if(j==0)flip("pulse");if(j==1){flip("tilt");sensor();}
                if(j==2)dialog().setItems(new String[]{"Выбрать видео","Вернуть обои"},(v,n)->{if(n==0)pick(51,"video/*");else stopFilm(true);}).show();
                if(j==3){opacity=(opacity+10)%101;if(opacity%10!=0)opacity=0;prefs.edit().putInt("opacity",opacity).apply();}
                if(j==4){bend=(bend+5)%45;prefs.edit().putInt("bend",bend).apply();}
                if(j==5)open(15);
            }else{
                if(j==0){flip("autoSub");msg("Обновление при открытом Refract и при следующем запуске");autoRefresh();}
                if(j==1)pick(52,"image/*");if(j==2)favorites();if(j==3)traffic();if(j==4)geo();if(j==5)tap(7);
            }
        }
        void pick(int id,String type){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE),id);}
        int opacity=prefs.getInt("opacity",0),bend=prefs.getInt("bend",0);
        String mark(String link){
            try{return android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(link.getBytes("UTF-8")),2);}catch(Exception e){throw new AssertionError();}
        }
        void favorites(){
            Set<String> stars=set("stars");ArrayList<String> names=new ArrayList<>();ArrayList<Runnable> actions=new ArrayList<>();
            for(Book.Entry entry:book.entries)for(int i=0;i<entry.keys.size();i++)if(stars.contains(mark(entry.keys.get(i)))){
                int n=i;names.add(entry.label()+" · "+entry.names.get(i));actions.add(()->{if(Tunnel.state!=0){msg("Сначала отключи VPN");return;}entry.node=n;selectEntry(entry);saveSub(subscription);open(0);go(0);});
            }
            if(names.isEmpty()){msg("Зажми карточку сервера и добавь его в избранное");return;}
            dialog().setTitle("Избранное").setItems(names.toArray(new String[0]),(v,j)->actions.get(j).run()).show();
        }
        void preview(int n){
            if(n>=links.size())return;
            try{
                String link=links.get(n),key=mark(link);
                java.net.InetSocketAddress host=QuickTools.endpoint(Profile.config(link,mtu,false));
                Set<String> stars=set("stars");boolean has=stars.contains(key);
                Set<String> omitted=set("noPilot");String fingerprint=Routes.key(link);
                boolean special=Routes.excluded(imported.get(n),link,book.active==null?"":book.active.title,Collections.emptySet());
                dialog().setTitle(hide?"Сервер":imported.get(n)).setMessage(Uri.parse(link).getScheme().toUpperCase(Locale.ROOT)+" · "+(hide?"•••":host.getHostString())+" · "+host.getPort()+"\n"+(book.active==null?"":book.active.label())).setPositiveButton(has?"Убрать из избранного":"В избранное",(v,j)->{
                    if(has)stars.remove(key);else stars.add(key);prefs.edit().putStringSet("stars",stars).apply();invalidate();
                }).setNeutralButton(special?"Белый список · только вручную":omitted.contains(fingerprint)?"Вернуть в AutoPilot":"Исключить из AutoPilot",(v,j)->{
                    if(special)return;
                    if(!omitted.remove(fingerprint))omitted.add(fingerprint);
                    prefs.edit().putStringSet("noPilot",omitted).apply();invalidate();
                }).setNegativeButton("Закрыть",null).show();
            }catch(Exception e){msg("Ошибка профиля");}
        }
        final Runnable hold=()->{if(this.touch.held&&!this.touch.traveled&&section==0&&tab==1&&pressed>=2&&pressed<=4&&!drag){int n=cursor+pressed-2;pressed=-1;drag=true;preview(n);}};
        boolean picking;int pilotToken;
        void pilot(){
            if(picking){picking=false;pilotToken++;msg("Проверка отменена");return;}int token=++pilotToken;
            picking=true;msg("AutoPilot · проверяю задержку");
            ArrayList<String> snapshot=new ArrayList<>(links),labels=new ArrayList<>(imported);
            String group=book.active==null?"":book.active.title;
            Set<String> excluded=set("noPilot");
            new Thread(()->{
                java.util.concurrent.ExecutorService pool=java.util.concurrent.Executors.newFixedThreadPool(5);
                ArrayList<java.util.concurrent.Callable<int[]>> jobs=new ArrayList<>();
                for(int i=0;i<snapshot.size();i++){int n=i;if(Routes.excluded(labels.get(n),snapshot.get(n),group,excluded))continue;jobs.add(()->{
                    String cfg=Profile.config(snapshot.get(n),mtu,false);
                    if(TileProfile.needsConfirmation(cfg))return null;
                    return new int[]{n,QuickTools.measure(QuickTools.endpoint(cfg),true)};
                });}
                int best=-1,min=Integer.MAX_VALUE;
                try{for(java.util.concurrent.Future<int[]> f:pool.invokeAll(jobs,12,java.util.concurrent.TimeUnit.SECONDS))try{
                    int[] a=f.get();if(a!=null&&a[1]<min){best=a[0];min=a[1];}
                }catch(Exception ignored){}}catch(Exception ignored){}finally{pool.shutdownNow();}
                int winner=best,ms=min;
                runOnUiThread(()->{
                    if(token!=pilotToken)return;picking=false;if(!resumed||!links.equals(snapshot)||Tunnel.state!=0||!opt("pilot"))return;
                    if(winner<0){msg("AutoPilot · нет подходящих узлов вне белых списков");return;}
                    if(Routes.excluded(imported.get(winner),links.get(winner),book.active==null?"":book.active.title,set("noPilot"))){msg("Список изменился, повтори выбор");return;}
                    node=winner;cursor=node/3*3;pager.reset(cursor);saveSub(subscription);msg("AutoPilot · "+ms+" мс");connectSelected();
                });
            }).start();
        }
        String bytes(long b){return String.format(Locale.US,"%.1f %s",b>=1048576?b/1048576.:b/1024.,b>=1048576?"МБ":"КБ");}
        void traffic(){
            Calendar cal=Calendar.getInstance();StringBuilder text=new StringBuilder("Сетевой трафик Refract во время сеансов\n\n");
            for(int j=0;j<7;j++){
                Date date=cal.getTime();String key="traffic"+new java.text.SimpleDateFormat("yyyyMMdd",Locale.US).format(date);
                text.append(new java.text.SimpleDateFormat("dd.MM",Locale.US).format(date)+"      "+bytes(prefs.getLong(key,0))+"\n");cal.add(Calendar.DATE,-1);
            }
            dialog().setTitle("За 7 дней").setMessage(text.toString()).setPositiveButton("Закрыть",null).show();
        }
        void autoRefresh(){
            removeCallbacks(refreshTask);if(!resumed||!opt("autoSub"))return;
            postDelayed(refreshTask,60000);
            if(restoring||busy||all||section!=0||book.active==null||System.currentTimeMillis()-prefs.getLong("updateTime",0)<21600000)return;
            queue.clear();for(Book.Entry e:book.entries)if(e.url!=null)queue.add(e);
            if(queue.isEmpty())return;
            prefs.edit().putLong("updateTime",System.currentTimeMillis()).apply();ok=0;total=queue.size();all=true;nextUpdate();
        }
        final Runnable refreshTask=this::autoRefresh;
        boolean resumed;
        void qr(Uri u){
            decoder.execute(()->{
                try{
                    Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),u),(dec,info,src)->{dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);dec.setTargetSampleSize(Math.max(1,Math.max(info.getSize().getWidth(),info.getSize().getHeight())/1500));});
                    int x=b.getWidth(),y=b.getHeight();int[] data=new int[x*y];b.getPixels(data,0,x,0,0,x,y);
                    com.google.zxing.BinaryBitmap image=new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(new com.google.zxing.RGBLuminanceSource(x,y,data)));
                    String raw=new com.google.zxing.qrcode.QRCodeReader().decode(image).getText().trim();
                    runOnUiThread(()->{if(!isDestroyed()&&!busy&&!all)acceptRaw(raw);});
                }catch(Exception e){runOnUiThread(()->msg("QR-код не распознан"));}
            });
        }
        android.hardware.SensorManager sensors=getSystemService(android.hardware.SensorManager.class);
        float tiltX,tiltY,pulse;
        final android.hardware.SensorEventListener listener=new android.hardware.SensorEventListener(){
            public void onAccuracyChanged(android.hardware.Sensor s,int v){}
            public void onSensorChanged(android.hardware.SensorEvent e){
                tiltX=.88f*tiltX+.12f*Math.max(-28,Math.min(28,e.values[0]*6));
                tiltY=.88f*tiltY+.12f*Math.max(-24,Math.min(24,(e.values[1]-5)*5));invalidate();
            }
        };
        void sensor(){
            sensors.unregisterListener(listener);tiltX=tiltY=0;
            if(!material&&resumed&&motion&&opt("tilt"))sensors.registerListener(listener,sensors.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER),android.hardware.SensorManager.SENSOR_DELAY_GAME);
        }
        volatile int filmId;Bitmap film;
        void stopFilm(boolean remove){filmId++;if(film!=null&&wave!=null){bg=new BitmapShader(wave,Shader.TileMode.MIRROR,Shader.TileMode.MIRROR);bg.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);}film=null;if(remove)prefs.edit().remove("video").apply();refresh();}
        void video(String path){
            if(material||path.isEmpty()||!resumed)return;
            int id=++filmId;
            new Thread(()->{
                try(android.media.MediaMetadataRetriever r=new android.media.MediaMetadataRetriever()){
                    r.setDataSource(Main.this,Uri.parse(path));
                    long len=Long.parseLong(r.extractMetadata(9));
                    long begin=SystemClock.elapsedRealtime();
                    while(id==filmId){
                        long at=SystemClock.elapsedRealtime();
                        Bitmap b=r.getScaledFrameAtTime(((at-begin)%len)*1000,3,720,1280);
                        if(b==null)throw new IOException();
                        java.util.concurrent.CountDownLatch ack=new java.util.concurrent.CountDownLatch(1);
                        runOnUiThread(()->{if(id==filmId){film=b;wall=null;invalidate();}ack.countDown();});
                        ack.await(500,java.util.concurrent.TimeUnit.MILLISECONDS);
                        if(!motion)break;
                        Thread.sleep(Math.max(8,67-SystemClock.elapsedRealtime()+at));
                    }
                }catch(Exception e){runOnUiThread(()->{if(id==filmId){stopFilm(true);msg("Не удалось открыть видео");}});}
            },"Refract-video").start();
        }
        void renderBackground(Canvas c){
            if(film!=null){
                bg=new BitmapShader(film,Shader.TileMode.MIRROR,Shader.TileMode.MIRROR);
                float zoom=Math.max(getWidth()/(float)film.getWidth(),getHeight()/(float)film.getHeight())*1.07f;
                drift.setScale(zoom,zoom);drift.postTranslate((getWidth()-film.getWidth()*zoom)/2+tiltX,(getHeight()-film.getHeight()*zoom)/2+tiltY);bg.setLocalMatrix(drift);
                tone();p.setShader(source);c.drawPaint(p);p.setShader(null);
            }else if(wave!=null)drawWaves(c);
            else{
                float zoom=motion&&opt("tilt")?1.09f:1;
                drift.setScale(zoom,zoom);drift.postTranslate(getWidth()*(1-zoom)/2+tiltX,getHeight()*(1-zoom)/2+tiltY);
                bg.setLocalMatrix(drift);tone();p.setShader(source);c.drawPaint(p);p.setShader(null);
            }
        }
        float originX=.87f,originY=.5f;
        RuntimeShader reveal;
        void tone(){
            if(saturationProgress<=0||saturationProgress>=1){source=bg;return;}
            if(reveal==null)reveal=new RuntimeShader("uniform shader base;uniform float2 center;uniform float radius;uniform float edge;half4 main(float2 p){half4 a=base.eval(p);float k=1.0-smoothstep(radius-edge,radius+edge,length(p-center));half l=dot(a.rgb,half3(0.213,0.715,0.072));return half4(mix(half3(l),a.rgb,k),a.a);}");
            float x=getWidth()*originX,y=getHeight()*originY,edge=getWidth()*.13f;
            float radius=(float)Math.hypot(Math.max(x,getWidth()-x),Math.max(y,getHeight()-y));
            reveal.setInputShader("base",bg);reveal.setFloatUniform("center",x,y);reveal.setFloatUniform("radius",(radius+2*edge)*saturationProgress-edge);reveal.setFloatUniform("edge",edge);source=reveal;
        }
        Shader source;
        org.json.JSONObject loc(String addr)throws Exception{
            java.net.HttpURLConnection con=(java.net.HttpURLConnection)new java.net.URL("https://ipwho.is/"+addr).openConnection();
            con.setConnectTimeout(6000);con.setReadTimeout(6000);con.setInstanceFollowRedirects(false);
            try(InputStream in=con.getInputStream()){org.json.JSONObject o=new org.json.JSONObject(new Scanner(in).useDelimiter("\\A").next());if(!o.optBoolean("success"))throw new IOException();return o;}finally{con.disconnect();}
        }
        void geo(){
            dialog().setTitle("IP и карта").setMessage("Refract выходит напрямую. Для карты ipwho.is получит прямой IP и IP выбранного сервера. Координаты приблизительные. Для проверки выхода VPN открой сайт в браузере, который идёт через VPN.").setPositiveButton("Карта",(v,i)->{
                String link=links.isEmpty()?null:links.get(node);java.net.InetSocketAddress live=Tunnel.peer;
                new Thread(()->{try{
                    org.json.JSONObject a=loc(""),b=a;
                    java.net.InetSocketAddress dest=live!=null?live:link==null?null:QuickTools.endpoint(Profile.config(link,mtu,false));
                    if(dest!=null){java.net.InetAddress ip=java.net.InetAddress.getByName(dest.getHostString());if(!ip.isSiteLocalAddress()&&!ip.isLoopbackAddress()&&!ip.isLinkLocalAddress())b=loc(ip.getHostAddress());}
                    Bitmap land;try(InputStream in=getAssets().open("land.png")){land=BitmapFactory.decodeStream(in);}
                    org.json.JSONObject stop=b;
                    runOnUiThread(()->{
                        if(isDestroyed())return;
                        View map=new View(Main.this){
                            long begin=SystemClock.uptimeMillis();
                            protected void onMeasure(int spec,int sh){int width=MeasureSpec.getSize(spec);setMeasuredDimension(width,width/2);}
                            protected void onDraw(Canvas c){
                                Paint q=new Paint(3);float w=getWidth(),h=getHeight();c.drawColor(0xff081c28);c.drawBitmap(land,null,new RectF(0,0,w,h),q);
                                float x=(float)((a.optDouble("longitude")+180)*w/360),y=(float)((90-a.optDouble("latitude"))*h/180);
                                float u=(float)((stop.optDouble("longitude")+180)*w/360),v=(float)((90-stop.optDouble("latitude"))*h/180);
                                Path path=new Path();path.moveTo(x,y);path.quadTo((x+u)/2,Math.max(0,Math.min(y,v)-w*.16f),u,v);
                                PathMeasure m=new PathMeasure(path,false);Path trace=new Path();float t=motion?Math.min(1,(SystemClock.uptimeMillis()-begin)/1200f):1;m.getSegment(0,m.getLength()*t,trace,true);
                                q.setColor(0xffffffff);q.setStrokeWidth(5);q.setStyle(Paint.Style.STROKE);c.drawPath(trace,q);q.setStyle(Paint.Style.FILL);c.drawCircle(x,y,9,q);q.setColor(0xffffb344);c.drawCircle(u,v,8,q);if(t<1)postInvalidateOnAnimation();
                            }
                        };
                        dialog().setTitle("Прямой IP · "+a.optString("country")+"\n"+a.optString("ip")+(a==stop?"":"\nСервер · "+stop.optString("country"))).setView(map).setPositiveButton("Закрыть",null).show();
                    });
                }catch(Exception e){runOnUiThread(()->msg("Геоданные недоступны"));}}).start();
            }).setNeutralButton("Браузер",(v,i)->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://ipwho.is/")));}catch(Exception e){msg("Нет браузера");}}).setNegativeButton("Отмена",null).show();
        }

        void connect(){
            if(Tunnel.state==0&&opt("pilot")&&!links.isEmpty()){pilot();return;}
            connectSelected();
        }
        void connectSelected(){
            if(Tunnel.state!=0){
                startService(new Intent(Main.this,Tunnel.class).setAction("stop"));return;
            }
            if(links.isEmpty()){open(4);return;}
            try{
                launch=new Intent(Main.this,Tunnel.class).putExtra("config",Profile.config(links.get(node),mtu,false))
                 .putExtra("name",hide?"Refract":imported.get(node)).putExtra("dns",dns[resolver]).putExtra("mtu",mtu);
                if(TileProfile.needsConfirmation(launch.getStringExtra("config"))){
                    open(9);return;
                }
                requestVpn();
            }catch(Exception ex){msg(t("Не удалось прочитать профиль","Profile error"));}
        }
        void requestVpn(){
            try{
                Intent permit=android.net.VpnService.prepare(Main.this);
                if(permit!=null)startActivityForResult(permit,22);else startForegroundService(launch);
            }catch(Exception ex){msg(t("Не удалось запустить VPN","Could not start VPN"));}
        }
        boolean share=false,remember=prefs.getBoolean("rememberSub",false);
        int noticePage;
        ChImport info=new ChImport();
        final java.util.concurrent.ExecutorService disk=java.util.concurrent.Executors.newSingleThreadExecutor();
        Book book=new Book();
        boolean restoring,all;
        ArrayDeque<Book.Entry> queue=new ArrayDeque<>();
        int ok,total,requestProfile;
        long switchedSub;
        void restore(){
            if(!remember)return;
            restoring=true;
            disk.execute(()->{
                try{
                    String raw=Vault.get(prefs);
                    Book stored=raw.isEmpty()?new Book():Book.read(raw,profile);
                    runOnUiThread(()->{restoring=false;if(remember&&stored.active!=null){book=stored;selectEntry(stored.active);}});
                }catch(Exception e){runOnUiThread(()->{restoring=false;msg(t("Не удалось восстановить подписки","Restore failed"));});}
            });
        }
        void selectEntry(Book.Entry e){
            book.active=e;subscription=e==null?null:e.url;bind(subscription);
            links=e==null?new ArrayList<>():e.keys;imported=e==null?new ArrayList<>():e.names;
            node=e==null?0:e.node;if(e!=null)profile=e.profile;
            cursor=node/3*3;pager.reset(cursor);previousPage=-1;switchedSub=SystemClock.uptimeMillis();
            publishPool();RefractTile.current=e==null?null:new TileProfile(links.get(node),imported.get(node));invalidate();
        }
        void publishPool(){
            dirty=true;
            ArrayList<TileProfile> choices=new ArrayList<>();
            for(int n=0;n<links.size();n++)choices.add(new TileProfile(links.get(n),imported.get(n),book.active==null?"":book.active.title));
            Tunnel.pool=choices;
        }
        void saveSub(java.net.URI ignored){
            publishPool();
            if(book.active!=null){book.active.node=node;RefractTile.current=new TileProfile(links.get(node),imported.get(node));}
            if(!remember||disk.isShutdown())return;
            try{
                String data=book.pack();
                disk.execute(()->{try{if(data.isEmpty())prefs.edit().remove("vault").apply();else Vault.put(prefs,data);}
                    catch(Exception ex){runOnUiThread(()->msg(t("Не удалось сохранить","Save failed")));}});
            }catch(Exception ex){msg("Save failed");}
        }
        void nextUpdate(){
            if(queue.isEmpty()){
                all=false;selectEntry(book.active);saveSub(subscription);
                report(t("Обновлено: ","Updated: ")+ok+" / "+total);return;
            }
            Book.Entry e=queue.removeFirst();bind(e.url);profile=e.profile;fetch(e.url,ua());
        }
        void choose(int direction){
            if(busy||restoring)return;
            if(book.active==null){open(4);return;}
            int n=book.entries.size();
            selectEntry(book.entries.get((book.entries.indexOf(book.active)+direction+n)%n));saveSub(subscription);
        }
        Sheet dialog(){return new Sheet(Main.this,material,material?accents[colorIndex]:0xffa1f3da,material?cards[colorIndex]:0xff172421);}
        void manage(){
            if(busy||restoring)return;
            Book.Entry e=book.active;
            if(e==null){open(4);return;}
            String[] options={t("Выбрать подписку","Select subscription"),t("Добавить из буфера","Add from clipboard"),t("Обновить","Refresh"),t("Обновить все","Refresh all"),t("Переименовать","Rename"),t("Удалить","Delete")};
            String title=e.label()+"  ·  "+e.keys.size()+"\n"+e.usage+"  "+e.expiry;
            dialog().setTitle(title.trim()).setItems(options,(dlg,j)->{
                if(j==0){
                    String[] items=new String[book.entries.size()];
                    for(int i=0;i<items.length;i++)items[i]=book.entries.get(i).label()+"  ·  "+clients[book.entries.get(i).profile];
                    dialog().setTitle(t("Подписки","Subscriptions")).setItems(items,(d,k)->{selectEntry(book.entries.get(k));saveSub(subscription);}).show();
                }else if(j==1)confirm();
                else if(j==2)refreshList();
                else if(j==3){
                    queue.clear();for(Book.Entry item:book.entries)if(item.url!=null)queue.add(item);
                    ok=0;total=queue.size();all=true;nextUpdate();
                }else if(j==4){
                    android.widget.EditText field=new android.widget.EditText(Main.this);field.setSingleLine();field.setTextColor(Color.WHITE);field.setText(e.label());field.selectAll();
                    dialog().setTitle(options[j]).setView(field).setPositiveButton(android.R.string.ok,(d,k)->{
                        String str=field.getText().toString().trim();if(!str.isEmpty())e.title=str.substring(0,Math.min(str.length(),64));saveSub(subscription);invalidate();
                    }).setNegativeButton(android.R.string.cancel,null).show();
                }else dialog().setTitle(options[j]+"?").setMessage(e.label()).setNegativeButton(android.R.string.cancel,null).setPositiveButton(options[j],(d,k)->{
                    book.entries.remove(e);selectEntry(book.entries.isEmpty()?null:book.entries.get(0));saveSub(subscription);
                }).show();
            }).show();
        }
        void strip(float y){
            float a=18,b=end-54;
            glass(a,y,b,y+46,17,0x85142534);
            label("‹",a+12,y+30,22,white,20);label("›",b-23,y+30,22,white,20);
            String name=book.active==null?t("Подписки","Subscriptions"):book.active.label();
            label(name,a+36,y+20,15,white,b-a-70);
            label(busy?t("Обновление…","Updating…"):(book.entries.indexOf(book.active)+1)+" / "+book.entries.size()+"   ·   "+clients[profile],a+36,y+36,11,soft,b-a-70);
            glass(end-46,y,end,y+46,16,0x75387770);label("+",end-31,y+31,24,white,25);
        }
        final RectF[] targets=new RectF[40];
        int origin=1,lastToggle=-1;
        long switched;
        boolean extended=prefs.getBoolean("extended",true),meta;
        String lastAgent="",lastHost="";
        boolean lastShare,lastMeta;
        void bind(java.net.URI u){
            pending=u;
            share=u!=null&&prefs.getBoolean("id."+ClientProfile.scope(u),false);
            meta=u!=null&&prefs.getBoolean("meta."+ClientProfile.scope(u),false);
        }
        void privacy(boolean identity){
            if(pending==null){msg(t("Сначала вставь ссылку в разделе «Подписки»","Import a URL under Subscriptions first"));return;}
            if(identity)share=!share;else meta=!meta;
            prefs.edit().putBoolean((identity?"id.":"meta.")+ClientProfile.scope(pending),identity?share:meta).apply();
        }
        Map<String,String> device(java.net.URI uri){
            if(uri==null)return Collections.emptyMap();
            String id="";
            if(share){
                String k="client."+ClientProfile.domain(uri);
                id=prefs.getString(k,"");
                if(id.isEmpty()){id=UUID.randomUUID().toString().replace("-","");prefs.edit().putString(k,id).apply();}
            }
            return ClientProfile.headers(share,meta,id,Build.VERSION.RELEASE,Build.MODEL,Locale.getDefault().getLanguage());
        }
        String ua(){return ClientProfile.agent(profile,extended);}
        String host(){return pending==null?t("Нет ссылки","No URL"):pending.getRawAuthority();}
        void open(int s){
            if(s==11)origin=section;if(s>=13)toolBack[s-13]=section>=13?toolBack[section-13]:section;
            boolean returning=s==0&&section!=0&&tab==2;
            if(returning){beginChange(2);enterMap();}
            old=section;section=s;transition=motion&&!returning?0:1;lastToggle=-1;Arrays.fill(targets,null);invalidate();
        }
        int[] toolBack=new int[3];
        void back(){if(section==0&&wide){wide=false;invalidate();return;}if(section!=0)open(section>=13?toolBack[section-13]:section==11?origin:section==10?4:section==9?0:(section==7||section==12)?2:section==6||section==8?4:section==1?0:1);else if(tab!=0)go(0);else finish();}
        boolean recording;
        void target(int id,float l,float y,float r,float b){
            if(recording&&id>=0)targets[id]=new RectF(l,y,r,b);
        }
        float gap;
        void group(String cap,float y,int n){
            label(cap,27,y-11,13,soft,w-54);
            glass(17,y,w-17,y+n*gap,23,0x96101e2b);
            for(int i=1;i<n;i++){
                ink(0x35ffffff);p.setStrokeWidth(.8f);canvas.drawLine(35,y+i*gap,w-35,y+i*gap,p);
            }
        }
        void line(int id,float y,String title,String value,int kind){
            float mid=y+gap*.5f;
            target(id,17,y,w-17,y+gap);
            float pulse=id<0?0:grow[id];
            if(pulse>.001f){
                ink(Color.argb((int)(38*Math.min(1,pulse)),255,255,255));
                canvas.drawRoundRect(21,y+3,w-21,y+gap-3,18,18,p);
            }
            float space=kind==1?83:kind==2?57:37;
            float limit=value.isEmpty()?w-space-38:(w-56)*.49f;
            label(title,35,mid+6,17+1.1f*pulse,white,limit);
            float max=w-space-43-limit;
            if(!value.isEmpty()){
                p.setTextSize(14);p.setTypeface(face);
                label(value,w-space-Math.min(max,p.measureText(value)),mid+5,14,soft,max);
            }
            if(kind==2)label("›",w-46,mid+7,23,soft,17);
            if(kind==1||kind==3){
                boolean enabled=kind==1;
                float f=enabled?1:0;
                if(id==lastToggle&&motion){
                    float t=Math.min(1,(SystemClock.uptimeMillis()-switched)/195f);
                    f=enabled?1-(1-t)*(1-t)*(1-t):(1-t)*(1-t)*(1-t);
                    if(t<1)postInvalidateOnAnimation();
                }
                float x=w-79;
                if(material){
                    ink(f>.5f?mint:0xff41494a);
                    canvas.drawRoundRect(x-3,mid-15,x+47,mid+15,15,15,p);
                    ink(f>.5f?0xff132421:soft);
                    canvas.drawCircle(x+12+20*f,mid,8+3*f+pulse,p);
                    return;
                }
                ink(Color.argb(150+(int)(85*f),(int)(104-25*f),(int)(119+104*f),(int)(134+49*f)));
                canvas.drawRoundRect(x,mid-13,x+46,mid+13,13,13,p);
                ink(0xfffafefe);canvas.drawCircle(x+13+20*f,mid,10.5f+pulse,p);
            }
        }
        void toggle(int id,float y,String title,boolean enabled){line(id,y,title,"",enabled?1:3);}
        void segment(float y,String[] values,int chosen,int start){
            float unit=(w-44)/values.length;
            for(int i=0;i<values.length;i++){
                int id=start+i;float x=22+unit*i;
                target(id,x,y,x+unit,y+gap);
                if(i==chosen){
                    ink(material?selectedColors[colorIndex]:0x40b8fcf0);canvas.drawRoundRect(x+1,y+5,x+unit-1,y+gap-5,18,18,p);
                    ink(material?0:0x68ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);canvas.drawRoundRect(x+1,y+5,x+unit-1,y+gap-5,18,18,p);
                }
                float size=16+grow[id];p.setTypeface(face);p.setTextSize(size);
                label(values[i],x+(unit-Math.min(unit-14,p.measureText(values[i])))*.5f,y+gap/2+6,size,i==chosen?mint:soft,unit-14);
            }
        }
        void layout(int s,float y){
            gap=Math.max(47,Math.min(64,(h-293)/6));
            float a=160+y,b=a+gap*2+43,c=b+gap*2+43;
            String appearance=t("Оформление","Appearance"),control=t("Управление","Controls"),spoof=t("Спуффер","Spoofer");
            if(s>=13){toolsPage(s,a,b,c);}else if(s==1){
                group(t("ПОДКЛЮЧЕНИЕ","CONNECTION"),a,3);
                line(11,a,t("Подписки","Subscriptions"),""+imported.size(),2);
                line(12,a+gap,spoof,clients[profile],2);
                line(13,a+2*gap,t("Сеть","Network"),"Xray",2);
                b+=gap;
                group(t("ПРИЛОЖЕНИЕ","APPLICATION"),b,3);
                line(14,b,appearance,"",2);line(15,b+gap,control,"",2);
                line(16,b+gap*2,t("Инструменты","Tools"),"AutoPilot",2);
                label("Refract   /   1.0",27,b+gap*3+29,13,soft,w-55);
            }else if(s==11){
                group(t("КЛИЕНТ ПОДПИСКИ","SUBSCRIPTION CLIENT"),a,2);
                segment(a,clients,profile,20);
                toggle(11,a+gap,t("Расширенный User-Agent","Extended User-Agent"),extended);
                group(t("ДАННЫЕ ДЛЯ  ·  ","DATA FOR  ·  ")+host(),b,2);
                toggle(12,b,t("ID установки","Installation ID"),share);
                toggle(13,b+gap,t("Модель, ОС и язык","Model, OS and language"),meta);
                group(t("ПРЕДПРОСМОТР ЗАПРОСА","REQUEST PREVIEW"),c,2);
                label(ua(),33,c+gap*.5f+6,15,white,w-66);
                line(14,c+gap,t("Повторить запрос","Retry request"),pending==null?"—":host(),2);
                label(pending==null?t("Для настроек устройства добавь HTTPS-подписку.","Import an HTTPS subscription to set device options."):t("Выбор сохранится для этого адреса.","Preferences saved for this origin."),25,c+2*gap+27,13,soft,w-50);
            }else if(s==4){
                group(t("ИМПОРТ","IMPORT"),a,2);
                line(12,a,busy?t("Загрузка…","Loading…"):t("Добавить","Import"),"Буфер / QR",2);
                line(11,a+gap,spoof,clients[profile],2);
                group(t("БИБЛИОТЕКА","LIBRARY"),b,2);
                line(13,b,t("Мои подписки","My subscriptions"),""+book.entries.size(),2);
                line(14,b+gap,t("Загрузка","Downloads"),timeout+" s",2);
                group(t("ПОСЛЕДНИЙ ЗАПРОС","LAST REQUEST"),c,2);
                line(15,c,t("Ответ провайдера","Provider response"),lastHost,2);
                label(result.isEmpty()?t("Нет запросов","No requests"):result,33,c+gap*1.5f+5,15,white,w-66);
            }else if(s==6){
                group(t("АДРЕС И ПРОФИЛЬ","SOURCE AND PROFILE"),a,2);
                label(host(),35,a+gap/2+6,17,white,w-70);
                line(15,a+gap,spoof,clients[profile],2);
                group(t("ДАННЫЕ И ХРАНЕНИЕ","DATA AND STORAGE"),b,3);
                toggle(12,b,t("Отправить ID установки","Send installation ID"),share);
                toggle(16,b+gap,t("Отправить модель, ОС и язык","Send model, OS and language"),meta);
                toggle(13,b+gap*2,t("Сохранить подписку","Keep subscription"),remember);
                c+=gap;
                group(t("ПОДТВЕРЖДЕНИЕ","CONFIRM"),c,1);
                segment(c,new String[]{t("Отмена","Cancel"),t("Загрузить","Fetch")},1,23);
                label(share?t("Провайдер может зарегистрировать новое устройство.","Provider may register a new device."):t("Другие подписки сохранятся.","Other subscriptions are kept."),24,c+gap+27,13,soft,w-48);
            }else if(s==12){
                group(t("ЖИВЫЕ ОБОИ","LIVE WALLPAPERS"),a,2);
                String[] names=waveNames();
                for(int n=0;n<2;n++)segment(a+n*gap,new String[]{names[2+n*2],names[3+n*2]},photo==null?theme-2-n*2:-1,20+n*2);
                group(t("СКОРОСТЬ ВОЛН","WAVE SPEED"),b,1);
                segment(b,new String[]{t("Стоп","Still"),t("Плавно","Slow"),t("Как в ролике","Ad speed")},rate,24);
                group(t("БЕЗ ДВИЖЕНИЯ","STATIC"),c-gap,1);
                segment(c-gap,new String[]{names[0],names[1]},photo==null?theme:-1,27);
                if(!motion)label(t("Анимации отключены в управлении","Animations disabled in Controls"),24,c+29,15,soft,w-48);
            }else if(s==2){
                group(t("СТИЛЬ ИНТЕРФЕЙСА","INTERFACE STYLE"),a,1);
                segment(a,new String[]{"Liquid Glass","Material 3"},material?1:0,20);
                b=a+gap+43;c=b+2*gap+43;
                if(material){
                    group(t("ЦВЕТ","ACCENT"),b,1);
                    segment(b,new String[]{t("Мята","Mint"),t("Лёд","Ice"),t("Сирень","Lilac"),t("Янтарь","Amber")},colorIndex,22);
                    group(t("БОКОВАЯ КНОПКА","SIDE BUTTON"),b+gap+43,1);
                    segment(b+gap+43,new String[]{t("Узкая","Slim"),t("Средняя","Medium"),t("Широкая","Wide")},edge==27?0:edge==34?1:2,26);
                    c=b+2*gap+86;
                    group(t("ТЕКСТ","TYPE"),c,1);
                }else{
                    group(t("ОБОИ","WALLPAPER"),b,2);
                    line(11,b,t("Выбрать фото","Choose photo"),"",2);
                    line(13,b+gap,t("Выбрать фон","Wallpaper"),photo!=null?t("Фото","Photo"):waveNames()[theme],2);
                    group(t("МАТЕРИАЛ И ТЕКСТ","MATERIAL AND TYPE"),c,3);
                    toggle(12,c,t("Сильное преломление","Strong refraction"),strong);
                    line(15,c+gap,t("Стекло и кнопка","Glass and button"),"",2);
                    c+=gap*2;
                }
                line(14,c,t("Шрифт","Font"),face==base?"Inter":t("Вернуть Inter","Restore Inter"),2);
            }else if(s==3){
                group(t("ОТКЛИК","FEEDBACK"),a,2);
                toggle(11,a,t("Вибрация","Haptics"),buzz);toggle(12,a+gap,t("Анимации","Motion"),motion);
                group(t("СКОРОСТЬ ПЕРЕХОДОВ","TRANSITION SPEED"),b,1);
                segment(b,new String[]{"180 ms","290 ms","420 ms"},speed==180?0:speed==290?1:2,20);
                group(t("БЫСТРЫЕ НАСТРОЙКИ","QUICK SETTINGS"),c-gap,2);
                line(15,c-gap,t("Добавить плитку","Add tile"),"Refract",2);
                toggle(16,c,t("Сохранять подписку","Keep subscription"),remember);
                label(t("Сохранение позволяет включать VPN после перезапуска.","Save for access after restarting the app."),25,c+gap+25,13,soft,w-50);
            }else if(s==5){
                group("DNS",a,1);segment(a,dns,resolver,20);
                group("MTU",b-gap,1);segment(b-gap,new String[]{"1280","1400","1500"},mtu==1280?0:mtu==1400?1:2,23);
                group(t("КОНФИДЕНЦИАЛЬНОСТЬ","PRIVACY"),c-2*gap,1);
                toggle(14,c-2*gap,t("Скрывать имя сервера","Hide server name"),hide);
                label(t("Для применения переподключи VPN.","Reconnect to apply changes."),24,c-gap+30,14,soft,w-48);
            }else if(s==7){
                group(t("СТЕКЛО","GLASS"),a,2);toggle(13,a,t("Цветная дисперсия","Color dispersion"),disp);
                line(14,a+gap,t("Оттенок","Tint"),new String[]{t("Чистый","Clear"),t("Лёд","Ice"),t("Лаванда","Lavender"),t("Янтарь","Amber")}[tint],2);
                group(t("ЗАТЕМНЕНИЕ ОБОЕВ","WALLPAPER DIMMING"),b,1);
                for(int i=0;i<8;i++){float u=(w-54)/8,x=27+i*u;target(26+i,x,b,x+u,b+gap);
                    ink(i<=shade/10?mint:0x50ffffff);canvas.drawRoundRect(x+2,b+gap/2-4,x+u-2,b+gap/2+4,4,4,p);}
                group(t("БОКОВАЯ КНОПКА","SIDE BUTTON"),c-gap,1);
                segment(c-gap,new String[]{t("Узкая","Slim"),t("Средняя","Medium"),t("Широкая","Wide")},edge==27?0:edge==34?1:2,20);
                label(t("Затемнение  ·  ","Dimming  ·  ")+shade+"%",27,c+30,14,soft,w-53);
            }else if(s==8){
                group(t("ТАЙМАУТ","TIMEOUT"),a,1);
                segment(a,new String[]{"8 s","15 s","30 s","60 s"},timeout==8?0:timeout==15?1:timeout==30?2:3,20);
                group(t("HTTPS В ПРЕДЕЛАХ ДОМЕНА","SAME-ORIGIN HTTPS"),b-gap,2);
                toggle(12,b-gap,t("Перенаправления","Redirects"),follow);
                line(13,b,t("Повторить запрос","Retry"),host(),2);
                group(t("ДИАГНОСТИКА","DIAGNOSTICS"),c-gap,2);
                line(14,c-gap,t("Результат","Result"),lastHost,2);
                label(lastAgent.isEmpty()?"—":lastAgent,33,c+gap/2+5,14,white,w-66);
                label(lastAgent.isEmpty()?"":("ID  "+state(lastShare)+"    ·    Android  "+state(lastMeta)),25,c+gap+27,14,soft,w-50);
            }
        }
        void options(int s,float offset){
            float e=end;end=w-18;
            alpha=1-Math.abs(offset);
            float y=offset*62;
            recording=s==section;
            if(recording)Arrays.fill(targets,null);
            target(10,12,8,121,70);
            glass(18-grow[10]*3,12+y-grow[10]*2,116+grow[10]*3,62+y+grow[10]*2,25,0x65152534);
            label(t("‹  Назад","‹  Back"),35,44+y,17,white,72);
            String[] titles={"",t("Настройки","Settings"),t("Оформление","Appearance"),t("Управление","Controls"),t("Подписки","Subscriptions"),t("Сеть","Network"),t("Подтверждение","Confirm"),t("Экран","Display"),t("Загрузка","Downloads"),t("Без TLS","No TLS"),t("Ответ провайдера","Provider response"),t("Спуффер","Spoofer"),t("Обои","Wallpaper"),"Автоматизация","Эффекты","Данные"};
            if(s>=13){
                float oldGap=gap;gap=45;
                glass(17,74+y,w-17,119+y,22,0x86142336);
                segment(74+y,new String[]{"VPN",t("Эффекты","Effects"),t("Данные","Data")},s-13,30);
                gap=oldGap;
            }else label(titles[s],20,111+y,34,white,w-40);
            if(s!=9&&s!=10){layout(s,y);alpha=1;end=e;return;}
            if(s==10){
                String a=info.title.isEmpty()?info.engine:info.title;
                String b=info.usage+"  "+info.expiry;
                label(hide?"••••":a,22,171+y,22,white,w-44);
                label(b.trim().isEmpty()?result:b,22,200+y,15,soft,w-44);
                int start=noticePage*3;
                for(int k=0;k<3&&start+k<info.notes.size();k++){
                    String val=info.notes.get(start+k);float yy=227+y+82*k;
                    glass(18,yy,w-18,yy+72,24,0x78122435);
                    int mid=val.length()>38?val.length()/2:val.length();
                    if(mid<val.length()&&Character.isLowSurrogate(val.charAt(mid)))mid++;
                    label(val.substring(0,mid),34,yy+(mid==val.length()?42:30),16,white,w-68);
                    if(mid<val.length())label(val.substring(mid),34,yy+52,16,white,w-68);
                }
                if(info.notes.isEmpty())label(t("Сообщений нет","No messages"),22,277+y,17,white,w-44);
                target(11,18,486,w-18,562);row(11,486+y,info.notes.size()>3?t("Дальше","Next"):t("К подпискам","Subscriptions"),info.engine+"  ·  "+(noticePage+1)+" / "+Math.max(1,(info.notes.size()+2)/3),false);
                alpha=1;end=e;return;
            }
            row(11,153+y,t("Отмена","Cancel"),t("Выбрать другой сервер","Choose another server"),false);
            row(12,241+y,t("Подключиться один раз","Connect once"),"VLESS · security=none",false);
            target(11,18,153,w-18,229);target(12,18,241,w-18,317);
            if(s==9){
                label(t("У этого узла нет TLS или REALITY.","No TLS or REALITY on this node."),22,370+y,18,white,w-44);
                label(t("Данные без своего шифрования могут быть видны","Unencrypted data may be visible"),22,401+y,16,white,w-44);
                label(t("по пути до сервера. Выбирай только знакомый узел.","on the way to the server. Use trusted nodes only."),22,427+y,16,white,w-44);
            }
            alpha=1;end=e;
        }
        String state(boolean f){return f?t("Включено","On"):t("Выключено","Off");}
        void msg(String s){Toast.makeText(Main.this,s,Toast.LENGTH_LONG).show();}
        String result="",details="";
        boolean follow=prefs.getBoolean("follow",true),disp=prefs.getBoolean("disp",true),hide=prefs.getBoolean("hide",false);
        int timeout=prefs.getInt("timeout",15),shade=prefs.getInt("shade",40),edge=prefs.getInt("edge",34),speed=prefs.getInt("speed",290),tint=prefs.getInt("tint",0);
        void report(String s){result=s;msg(s);invalidate();}
        void confirm(){
            try{
                ClipData clip=getSystemService(ClipboardManager.class).getPrimaryClip();
                acceptRaw(clip.getItemAt(0).getText().toString().trim());
            }catch(Exception e){msg("Нет ссылки в буфере");}
        }
        void acceptRaw(String raw){
            try{
                if(!raw.regionMatches(true,0,"https://",0,8)){
                    if(raw.startsWith("http://")){report(t("Нужна защищённая ссылка HTTPS","HTTPS required"));return;}
                    loadList(raw,null,ua());return;
                }
                java.net.URI u=new java.net.URI(raw);
                if(u.getHost()==null||u.getUserInfo()!=null)throw new IOException();
                bind(u);Book.Entry match=book.find(u);if(match!=null)profile=match.profile;open(6);
            }catch(Exception e){report(t("Проверь ссылку в буфере обмена","Check clipboard contents"));}
        }
        void fetch(java.net.URI u,String agent){loadList(null,u,agent);}
        void loadList(String text,java.net.URI url,String agent){
            requestProfile=profile;busy=true;updated=0;result=details="";invalidate();
            int seconds=timeout;boolean redirects=follow;
            Map<String,String> request=device(url);
            lastShare=request.containsKey("x-hwid");lastMeta=request.containsKey("x-device-os");
            lastHost=url==null?t("Буфер обмена","Clipboard"):url.getHost();
            lastAgent=url==null?"":agent;
            Map<String,List<String>> response=new LinkedHashMap<>();
            ChImport batch=new ChImport();
            new Thread(()->{
                ArrayList<String> names=new ArrayList<>(),keys=new ArrayList<>();
                String failure="";int skipped=0;Map<String,Integer> causes=new LinkedHashMap<>();
                try{
                    String raw=url==null?text:Subscription.get(url,agent,seconds,redirects,request,response);
                    for(String link:batch.parse(raw,response)){
                        try{
                            if(link.length()>32768)throw new IOException();
                            Profile.config(link,mtu,false);
                            Uri u=Uri.parse(link);
                            String title=u.getFragment();
                            if(title==null||title.trim().isEmpty())title=u.getScheme()+" #"+(keys.size()+1);
                            names.add(title.substring(0,Math.min(64,title.length())).replaceAll("[\\p{Cntrl}]"," "));
                            keys.add(link);
                        }catch(Exception ex){skipped++;
                            if(ex instanceof Subscription.Problem&&((Subscription.Problem)ex).eng.equals("Local or empty address"))batch.noticeFrom(link);
                            String reason=ex instanceof Subscription.Problem?t(((Subscription.Problem)ex).ru,((Subscription.Problem)ex).eng):ex instanceof IllegalArgumentException?t("Ошибка кодирования ссылки","Invalid URL encoding"):ex.getClass().getSimpleName();
                            causes.put(reason,causes.getOrDefault(reason,0)+1);
                        }
                    }
                    if(keys.isEmpty()&&!causes.isEmpty())failure=Collections.max(causes.entrySet(),Map.Entry.comparingByValue()).getKey();
                }catch(Subscription.Problem e){failure=t(e.ru,e.eng);}
                catch(java.net.UnknownHostException e){failure=t("DNS не нашёл адрес подписки","DNS lookup failed");}
                catch(java.net.SocketTimeoutException e){failure=t("Истекло время ожидания","Request timeout");}
                catch(javax.net.ssl.SSLException e){failure=t("Ошибка защищённого соединения TLS","TLS connection failed");}
                catch(java.net.ConnectException e){failure=t("Нет соединения с сервером","Connection failed");}
                catch(Exception e){failure=t("Ошибка загрузки · ","Load failed · ")+e.getClass().getSimpleName();}
                catch(StackOverflowError e){failure=t("Слишком глубокий JSON","JSON too deeply nested");}
                if(keys.isEmpty()&&!batch.notes.isEmpty())failure=t("Нет узлов · получены сообщения","No nodes · messages received");
                if(keys.isEmpty()&&failure.isEmpty())failure=t("Нет поддерживаемых узлов","No supported nodes");
                String error=failure;int lost=skipped;
                runOnUiThread(()->{
                    busy=false;info=batch;noticePage=0;
                    StringBuilder report=new StringBuilder();
                    for(Map.Entry<String,Integer> pair:causes.entrySet())report.append(pair.getValue()).append(" × ").append(pair.getKey()).append("\n");
                    details=report.toString().trim();
                    if(isDestroyed())return;
                    int accepted=keys.size();
                    if(all){
                        if(error.isEmpty()){
                            Book.Entry e=book.update(url,requestProfile,keys,names,batch);ok++;
                            if(e==book.active){links=e.keys;imported=e.names;node=e.node;cursor=node/3*3;pager.reset(cursor);}
                        }
                        nextUpdate();return;
                    }
                    if(!error.isEmpty()){report(error);if(!info.notes.isEmpty()&&section==4)open(10);return;}
                    selectEntry(book.update(url,requestProfile,keys,names,batch));
                    if(url!=null)updated=SystemClock.uptimeMillis();
                    times.clear();sampled.clear();previousPage=-1;saveSub(subscription);report(t("Принято: ","Imported: ")+accepted+(lost==0?"":t(" · Пропущено: "," · Skipped: ")+lost));
                });
            }).start();
        }
        void setting(int j){
            if(all||restoring)return;
            if(section==9){open(0);if(j==1&&launch!=null)requestVpn();return;}
            lastToggle=j+11;switched=SystemClock.uptimeMillis();
            if(section>=13){toolsTap(j);return;}if(section==1){if(j==5)open(13);else open(new int[]{4,11,5,2,3}[j]);return;}
            if(section==11){
                if(j==0){extended=!extended;prefs.edit().putBoolean("extended",extended).apply();}
                if(j==1||j==2)privacy(j==1);
                if(j==3&&!busy){if(pending!=null)open(6);else msg(t("Сначала добавь ссылку","Import a URL first"));}
                return;
            }
            if(section==10){if(info.notes.size()>3)noticePage=(noticePage+1)%((info.notes.size()+2)/3);else open(4);return;}
            if(section==6){
                if(j==4){open(11);return;}if(j==1||j==5){privacy(j==1);return;}
                if(j==2){
                    remember=!remember;prefs.edit().putBoolean("rememberSub",remember).apply();
                    if(!remember)disk.execute(()->prefs.edit().remove("vault").apply());return;
                }
                open(4);if(j==0&&pending!=null&&!busy)fetch(pending,ua());return;
            }
            if(section==2){if(j==4){open(7);return;}if(j==3){
                if(face!=base){face=base;font.delete();}
                else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),23);
            }if(j<3)tap(new int[]{5,6,8}[j]);return;}
            if(section==7){
                if(j==0)shade=(shade+10)%80;
                if(j==1)edge=edge==34?39:edge==39?27:34;
                if(j==2)disp=!disp;
                if(j==3)tint=(tint+1)%4;
                prefs.edit().putInt("shade",shade).putInt("edge",edge).putBoolean("disp",disp).putInt("tint",tint).apply();
            }
            if(section==8){
                if(j==0)timeout=timeout==15?30:timeout==30?60:timeout==60?8:15;
                if(j==1)follow=!follow;
                if(j==2&&!busy){if(pending!=null)open(6);else msg(t("Сначала добавь ссылку","Import a URL first"));}
                if(j==3){if(!details.isEmpty()&&info.notes.isEmpty())msg(details);open(10);}
                prefs.edit().putInt("timeout",timeout).putBoolean("follow",follow).apply();
            }
            if(section==3){
                if(j==4){RefractTile.offer(Main.this);return;}
                if(j==5){
                    remember=!remember;prefs.edit().putBoolean("rememberSub",remember).apply();
                    if(remember&&!links.isEmpty())saveSub(subscription);
                    else if(!remember)disk.execute(()->prefs.edit().remove("vault").apply());
                    return;
                }
                if(j==2){speed=speed==290?420:speed==420?180:290;prefs.edit().putInt("speed",speed).apply();}
                if(j==3)open(7);
                if(j==0)buzz=!buzz;if(j==1){motion=!motion;sensor();if(prefs.contains("video"))video(prefs.getString("video",""));}
                prefs.edit().putBoolean("buzz",buzz).putBoolean("motion",motion).apply();
            }
            if(section==4){if(j==3)open(8);
                if(j==0){open(11);return;}if(j==4){open(10);return;}
                if(j==1&&!busy)dialog().setItems(new String[]{t("Из буфера обмена","From clipboard"),"QR · "+t("Из фото","From photo")},(v,n)->{if(n==0)confirm();else pick(52,"image/*");}).show();
                if(j==2){if(book.active==null)confirm();else manage();}
            }
            if(section==5){if(j==3){hide=!hide;prefs.edit().putBoolean("hide",hide).apply();}
                if(j==0)tap(7);
                if(j==1)resolver=(resolver+1)%dns.length;
                if(j==2)mtu=mtu==1500?1400:mtu==1400?1280:1500;
                prefs.edit().putInt("resolver",resolver).putInt("mtu",mtu).apply();
            }
        }
        Screen(){
            super(Main.this);if(font.exists()){Typeface f=new Typeface.Builder(font).build();if(f!=null)face=f;}
            try(InputStream f=getAssets().open("lens.agsl")){
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] buf=new byte[4096];int n;
                while((n=f.read(buf))!=-1)bytes.write(buf,0,n);
                code=bytes.toString("UTF-8");
            }catch(IOException ex){throw new RuntimeException(ex);}
            setOnApplyWindowInsetsListener((v,i)->{requestLayout();invalidate();return i;});
        }
        String t(String ru,String english){return en?english:ru;}
        Bitmap wave;
        final Matrix drift=new Matrix();
        int rate=prefs.getInt("waveRate",2);
        double phase;
        long waveLast;
        String[] waveNames(){return en?new String[]{"Ocean","Sunset","Refract","Iris","Jade","Ember"}:new String[]{"Океан","Закат","Refract","Ирис","Нефрит","Янтарь"};}
        final java.util.concurrent.ExecutorService decoder=java.util.concurrent.Executors.newSingleThreadExecutor();
        void loadWaves(){
            if(theme<2)return;
            int id=theme-2,token=++generation;
            decoder.execute(()->{
                try(InputStream in=getAssets().open("wave"+id+".png")){
                    Bitmap image=BitmapFactory.decodeStream(in);
                    runOnUiThread(()->{
                        if(token!=generation||isDestroyed()||image==null)return;
                        wave=image;wall=null;
                        bg=new BitmapShader(image,Shader.TileMode.MIRROR,Shader.TileMode.MIRROR);
                        bg.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
                        waveLast=0;refresh();
                    });
                }catch(IOException ignored){}
            });
        }
        final ColorMatrixColorFilter[] tones=new ColorMatrixColorFilter[64];
        ColorFilter wallpaperTone;
        float saturationProgress;
        long toneTime=-1;
        void updateTone(long now){
            float target=on?1f:0f;
            float step=Math.min(64,now-toneTime)/600f;
            toneTime=now;
            if(!motion)saturationProgress=target;
            else if(on)saturationProgress=Math.min(1f,saturationProgress+step);
            else saturationProgress=Math.max(0f,saturationProgress-step);
            float x=saturationProgress;
            int index=Math.round(64*x*x*(3-2*x));
            if(index==64)wallpaperTone=null;
            else{
                if(tones[index]==null){
                    ColorMatrix matrix=new ColorMatrix();
                    matrix.setSaturation(index/64f);
                    tones[index]=new ColorMatrixColorFilter(matrix);
                }
                wallpaperTone=tones[index];
            }
            if(x!=target)postInvalidateOnAnimation();
        }
        void drawWaves(Canvas c){
            long time=SystemClock.uptimeMillis();
            boolean animate=rate>0&&motion&&isShown()&&getWindowVisibility()==VISIBLE;
            if(animate&&waveLast>0)phase+=Math.min(64,time-waveLast)*(rate==1?.00032:.001);
            waveLast=time;
            pulse+=((motion&&rate>0&&opt("pulse")&&on?Math.min(1,Tunnel.rate/1500000f):0)-pulse)*.09f;
            float unit=Math.max(getWidth()/540f,getHeight()/960f)*(1+.08f*pulse);
            drift.setScale(unit*2/3,unit*2/3);
            drift.postTranslate(tiltX+(getWidth()-540*unit)/2+unit*(-212+128*(float)Math.sin(.76*phase)),
                tiltY+(getHeight()-960*unit)/2+unit*(-285+176*(float)Math.cos(.87*phase)));
            bg.setLocalMatrix(drift);
            tone();p.setShader(source);c.drawPaint(p);p.setShader(null);
            if(animate)postInvalidateOnAnimation();
        }
        void refresh(){wall=null;fade=1;invalidate();}
        void wallpaper(){
            int a=getWidth(),b=getHeight();
            wall=Bitmap.createBitmap(a,b,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(wall);
            p.reset();p.setAntiAlias(true);p.setFilterBitmap(true);
            if(photo!=null){
                float s=Math.max((float)a/photo.getWidth(),(float)b/photo.getHeight());
                float x=(a-photo.getWidth()*s)/2,y=(b-photo.getHeight()*s)/2;
                c.drawBitmap(photo,null,new RectF(x,y,a-x,b-y),p);
                c.drawColor(0x63000a16);
            }else{
                int[] palette=theme==0?new int[]{0xff071525,0xff134452,0xff61b8ba,0xffb8ede3}:new int[]{0xff150f24,0xff54355b,0xffcf7967,0xffffdab2};
                c.drawColor(palette[0]);
                c.scale(a/400f,b/800f);
                for(int k=0;k<4;k++){
                    c.save();c.translate(0,k*179-78);
                    if(k%2==1){c.translate(400,0);c.scale(-1,1);}
                    for(int i=0;i<320;i+=4){
                        float f=i/320f;
                        Path path=new Path();path.moveTo(-10,225+i);
                        path.cubicTo(144,440-i*.1f,230,10+i*1.6f,410,58+i*.44f);
                        path.lineTo(410,900);path.lineTo(-10,900);path.close();
                        float v=(float)Math.exp(-f*6);
                        int base=palette[i<14?3:2];
                        p.setColor(Color.rgb((int)(Color.red(base)*v+Color.red(palette[0])*(1-v)),(int)(Color.green(base)*v+Color.green(palette[0])*(1-v)),(int)(Color.blue(base)*v+Color.blue(palette[0])*(1-v))));
                        if(i%9==0)p.setAlpha(175);
                        c.drawPath(path,p);
                    }
                    c.restore();
                }
            }
            bg=new BitmapShader(wall,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
            bg.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        }
        void ink(int color){
            p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);
            p.setAlpha(Math.round(Color.alpha(color)*alpha));
        }
        void label(String s,float x,float y,float size,int color,float width){
            ink(color);p.setTypeface(face);
            p.setTextSize(size);if(p.measureText(s)>width)p.setTextSize(size*width/p.measureText(s));
            canvas.drawText(s,x,y,p);
        }
        Canvas canvas;
        final GlassMotion touch=new GlassMotion();
        float driftX,driftY;
        int drawingSection;
        void glass(float l,float y,float r,float b,float radius,int tint){
            if(material){
                driftX=driftY=0;
                boolean rail=b-y>(r-l)*4;
                boolean picked=tint==0x77388078||tint==0x85316461||tint==0x80407869||tint==0x75387770;
                int tone=rail?(on?selectedColors[colorIndex]:cards[colorIndex]):picked?selectedColors[colorIndex]:cards[colorIndex];
                float corner=rail?29:Math.min(radius,b-y>60?18:24);
                ink(tone);canvas.drawRoundRect(l,y,r,b,corner,corner,p);
                if(touch.held&&touch.touches(drawingSection,l,y,r,b)){
                    ink(0x21ffffff);canvas.drawRoundRect(l,y,r,b,corner,corner,p);
                }
                return;
            }
            boolean live=motion&&drawingSection==section&&touch.touches(drawingSection,l,y,r,b);
            float strength=live?Math.max(0,Math.min(1.15f,touch.amount)):0;
            float ww=r-l,hh=b-y;
            boolean rail=hh>ww*4;
            boolean block=ww>300&&hh>90;
            float limitX=rail?6:block?4:9;
            float limitY=rail?5:block?4:hh>90?3:4;
            float sx=live?touch.dx*limitX/12:0,sy=live?touch.dy*limitY/12:0;
            float stretchX=.33f*Math.abs(sx),stretchY=.34f*Math.abs(sy);
            l+=sx-stretchX;r+=sx+stretchX;
            y+=sy-stretchY;b+=sy+stretchY;
            if(rail){r=Math.min(w-2,r);l=Math.max(end+2,l);y=Math.max(2,y);b=Math.min(h-2,b);}
            driftX=sx*.75f;driftY=sy*.75f;
            radius=Math.min(Math.min(r-l,b-y)*.5f,radius+strength*2);
            float fx=Math.max(l,Math.min(r,touch.x)),fy=Math.max(y,Math.min(b,touch.y));
            float reach=Math.min(146,Math.min(ww,hh)*1.5f);
            RectF rect=new RectF(l,y,r,b);
            RuntimeShader shader=lenses[count];
            if(shader==null)shader=lenses[count]=new RuntimeShader(code);
            count++;
            shader.setInputShader("content",source);
            shader.setFloatUniform("size",rect.width()*d,rect.height()*d);
            shader.setFloatUniform("offset",-l*d,-y*d-top);
            shader.setFloatUniform("finger",fx*d,fy*d+top);
            shader.setFloatUniform("pressure",strength);
            shader.setFloatUniform("reach",reach*d);
            float rad=radius*d;
            shader.setFloatUniform("cornerRadii",rad,rad,rad,rad);
            shader.setFloatUniform("refractionHeight",Math.min(rad,(16+strength*4)*d));
            shader.setFloatUniform("refractionAmount",-(bend>0?bend:strong?26:11)*(1+.22f*strength)*d);
            shader.setFloatUniform("depthEffect",.15f);
            shader.setFloatUniform("chromaticAberration",disp?(strong?.36f:.08f):0f);
            canvas.save();canvas.translate(0,-top/d);canvas.scale(1/d,1/d);
            ink(white);p.setShader(shader);p.setColorFilter(saturationProgress==0?wallpaperTone:null);
            canvas.drawRoundRect(l*d,y*d+top,r*d,b*d+top,rad,rad,p);p.setColorFilter(null);canvas.restore();
            if(this.tint!=0){ink(this.tint==1?0x352399ff:this.tint==2?0x459560ee:0x42ea8532);canvas.drawRoundRect(rect,radius,radius,p);}ink(Color.argb(Color.alpha(tint)*(100-opacity)/100,Color.red(tint),Color.green(tint),Color.blue(tint)));canvas.drawRoundRect(rect,radius,radius,p);
            ink(white);p.setShader(new LinearGradient(l,y,r,b,new int[]{0xdfffffff,0x24ffffff,0x8affffff,0x16ffffff,0xc0ffffff},null,Shader.TileMode.CLAMP));
            p.setStrokeWidth(1.05f);p.setStyle(Paint.Style.STROKE);
            canvas.drawRoundRect(rect,radius,radius,p);
            if(strength>.005f){
                ink(white);
                p.setShader(new RadialGradient(fx,fy,reach,new int[]{0xdbffffff,0x82ffffff,0x00ffffff},null,Shader.TileMode.CLAMP));
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.6f);
                p.setAlpha(Math.round(225*strength*alpha/1.15f));
                canvas.drawRoundRect(rect,radius,radius,p);
            }
        }
        String time(){
            long n=on?(SystemClock.elapsedRealtime()-start)/1000:0;
            return String.format(Locale.US,"%02d:%02d:%02d",n/3600,n/60%60,n%60);
        }
        float end;
        void row(int id,float y,String title,String sub,boolean selected){
            float m=-3*grow[id];canvas.save();float scale=1+grow[id]*.024f;canvas.scale(scale,scale,(end+18)/2,y+38);
            glass(18+m,y+m,end-m,y+76-m,26,selected?0x77388078:0x78122435);
            canvas.translate(driftX,driftY);label(title,37,y+33,20,white,end-85);
            label(sub,37,y+55,13,soft,end-66);
            label(selected?"✓":"›",end-33,y+43,22,selected?mint:white,23);canvas.restore();
        }
        final ServerPager pager=new ServerPager();
        int axis;
        VelocityTracker tracker;
        float stride(){return end+6;}
        final java.util.concurrent.ExecutorService tests=java.util.concurrent.Executors.newFixedThreadPool(3);
        final Map<String,Integer> times=new HashMap<>();
        final Map<String,Long> sampled=new HashMap<>();
        final Set<String> probing=new HashSet<>();
        long settledAt;
        int previousPage=-1;
        void checkVisible(){
            if(section!=0||tab!=1||Math.abs(pos-1)>.04f||pager.held||Math.abs(pager.position-pager.target)>.025f||links.isEmpty()){
                previousPage=-1;return;
            }
            long now=SystemClock.elapsedRealtime();
            if(previousPage!=cursor){previousPage=cursor;settledAt=now;postInvalidateDelayed(190);return;}
            if(now-settledAt<180||tests.isShutdown())return;
            checkPage(false);
        }
        void checkPage(boolean manual){
            if(tests.isShutdown()||links.isEmpty())return;
            long now=SystemClock.elapsedRealtime();
            int first=cursor,stop=ServerPager.stop(first,links.size());
            for(int i=first;i<stop;i++){
                final String link=links.get(i);
                if(!ServerPager.needsProbe(probing.contains(link),manual,now-sampled.getOrDefault(link,-60001L)))continue;
                probing.add(link);
                tests.execute(()->{
                    int result;
                    try{
                        java.net.InetSocketAddress peer=QuickTools.endpoint(Profile.config(link,1500,false));
                        result=QuickTools.measure(peer,true);
                    }catch(Exception e){result=-1;}
                    final int ms=result;
                    runOnUiThread(()->{
                        probing.remove(link);
                        if(isDestroyed()||!links.contains(link))return;
                        times.put(link,ms);sampled.put(link,SystemClock.elapsedRealtime());invalidate();
                    });
                });
            }
        }
        void latency(int item,float left,float y,float right){
            String key=links.get(item);
            Integer ms=times.get(key);
            float x=left+68;
            boolean waiting=ms==null||probing.contains(key);
            int bars=waiting||ms<0?0:ms<90?4:ms<160?3:ms<270?2:1;
            int color=waiting?soft:ms<0?0xffffb3ac:ms<120?mint:ms<240?0xffffdd9b:0xffffb3ac;
            for(int k=0;k<4;k++){
                ink(k<bars?color:0x5cffffff);
                canvas.drawRoundRect(x+5*k,y+56-(4+3*k),x+5*k+3,y+56,1.3f,1.3f,p);
            }
            label(waiting?"…":ms<0?t("Нет ответа","Timeout"):ms+t(" мс"," ms"),x+26,y+56,14,color,right-x-55);
        }
        void pingPageButton(float z,int page){
            int first=page*3,stop=ServerPager.stop(first,links.size()),pendingCount=0;
            for(int i=first;i<stop;i++)if(probing.contains(links.get(i)))pendingCount++;
            boolean running=pendingCount>0;
            float y=z+ServerPager.pingTop(links.size()),m=2.4f*grow[36];
            glass(18-m,y-m,end+m,y+48+m,16,running?0x85316461:0x84122233);
            float x=43+driftX,cy=y+24+driftY;
            canvas.save();
            ink(running?mint:white);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.9f);
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            if(running){
                if(motion){canvas.rotate((SystemClock.uptimeMillis()%850)*360f/850,x,cy);postInvalidateOnAnimation();}
                canvas.drawArc(x-8,cy-8,x+8,cy+8,-90,265,false,p);
            }else{
                Path pulse=new Path();
                pulse.moveTo(x-10,cy);pulse.lineTo(x-5,cy);pulse.lineTo(x-2,cy-8);
                pulse.lineTo(x+2,cy+8);pulse.lineTo(x+5,cy);pulse.lineTo(x+10,cy);
                canvas.drawPath(pulse,p);
            }
            canvas.restore();
            label(running?t("Проверяю…","Testing…"):t("Проверить пинг","Check ping"),64,cy+6,16+grow[36]*.5f,white,end-130);
            String counter=running?(stop-first-pendingCount)+" / "+(stop-first):"× "+(stop-first);
            label(counter,end-48,cy+5,14,running?mint:soft,37);
        }
        void drawServers(float z){
            int size=imported.size(),pages=ServerPager.pages(size);
            if(size==0){row(2,z,t("Добавить","Import"),"VLESS / Trojan",false);return;}
            float base=alpha;
            canvas.save();
            canvas.clipRect(6,z-10,end+10,z+266);
            int center=Math.round(pager.position);
            for(int index=Math.max(0,center-1);index<=Math.min(pages-1,center+1);index++){
                for(int j=0;j<3&&index*3+j<size;j++){
                    int item=index*3+j;
                    float off=index-pager.position;
                    float phase=motion?off*(1+.045f*j*(1-Math.min(1,Math.abs(off)))):off;
                    float dist=Math.min(1,Math.abs(phase));
                    float x=phase*stride(),y=z+j*88;
                    if(x>end||x+end<0)continue;
                    float bump=dist*dist*(3-2*dist);
                    alpha=base*(1-.82f*bump);
                    float pad=motion?6*bump:0;
                    float press=index==pager.target?grow[j+2]:0;
                    float l=x+18+pad-3*press,r=x+end-pad+3*press;
                    boolean selected=item==node;
                    glass(l,y+pad-3*press,r,y+76-pad+3*press,26,selected?0x77388078:0x78122435);
                    l+=driftX;r+=driftX;y+=driftY;
                    label(hide?"••••••":imported.get(item),l+19,y+33,20+press,white,r-l-65);
                    label((prefs.getStringSet("stars",Collections.emptySet()).contains(mark(links.get(item)))?"★":"#")+(item+1),l+19,y+56,13,soft,42);latency(item,l,y,r);
                    label(selected?"✓":"›",r-33,y+43,22,selected?mint:white,23);
                }
            }
            canvas.restore();alpha=base;
            int current=ServerPager.bound(center,size);
            pingPageButton(z,current);
            if(pages<2)return;
            float mid=z+286;
            label((current*3+1)+"–"+Math.min(current*3+3,size)+" / "+size,21,mid+5,14,soft,96);
            float left=124,span=end-left-5;
            if(pages<=12){
                float slot=span/pages;
                for(int k=0;k<pages;k++){
                    float cx=left+slot*(k+.5f);
                    ink(0x75ffffff);canvas.drawCircle(cx,mid,2.4f,p);
                }
                float px=left+slot*(.5f+Math.max(0,Math.min(pages-1,pager.position)));
                float half=Math.min(slot*.42f,7)+Math.abs(pager.position-center)*3;
                ink(mint);canvas.drawRoundRect(px-half,mid-3,px+half,mid+3,3,3,p);
            }else{
                ink(0x50ffffff);canvas.drawRoundRect(left,mid-2,left+span,mid+2,2,2,p);
                float ball=left+(span-18)*Math.max(0,Math.min(1,pager.position/(pages-1)));
                ink(mint);canvas.drawRoundRect(ball,mid-3,ball+18,mid+3,3,3,p);
            }
        }
        void pageChange(int oldPage){
            cursor=pager.target*3;
            if(oldPage!=pager.target&&buzz)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            invalidate();
        }
        void finishSwipe(boolean cancel){
            if(pager.held){
                float v=0;
                if(tracker!=null){tracker.computeCurrentVelocity(1000);v=-tracker.getXVelocity()/d/stride();}
                int prev=pager.target;
                pager.release(v,imported.size(),cancel);
                pageChange(prev);
            }
            if(tracker!=null){tracker.recycle();tracker=null;}
            axis=0;drag=false;pressed=-1;
        }
        java.net.URI subscription;

        boolean measuring;
        String checked="";
        int delay;
        long updated;
        void refreshList(){
            if(busy||restoring)return;
            if(book.active!=null)profile=book.active.profile;
            if(subscription==null){
                open(4);msg(t("Добавь HTTPS-подписку для обновления","Import an HTTPS subscription first"));return;
            }
            bind(subscription);fetch(subscription,ua());
        }
        String measuredNode(){
            return Tunnel.state==2?"vpn:"+Tunnel.since:links.isEmpty()?"":links.get(node);
        }
        void probe(){
            if(measuring)return;
            String selected=measuredNode();
            if(selected.isEmpty()){msg(t("Сначала выбери сервер","Select a server first"));return;}
            final java.net.InetSocketAddress running=Tunnel.state==2?Tunnel.peer:null;
            if(selected.startsWith("vpn:")&&running==null)return;
            measuring=true;invalidate();
            new Thread(()->{
                int value;
                try{
                    java.net.InetSocketAddress peer=running!=null?running:QuickTools.endpoint(Profile.config(selected,1500,false));
                    value=QuickTools.measure(peer);
                }catch(java.net.UnknownHostException e){value=-2;}catch(Exception e){value=-1;}
                int ms=value;
                runOnUiThread(()->{
                    measuring=false;
                    if(!isDestroyed()&&selected.equals(measuredNode())){
                        delay=ms;checked=selected;
                        if(running==null){times.put(selected,ms);sampled.put(selected,SystemClock.elapsedRealtime());}
                        else if(node<links.size())try{
                            if(running.equals(QuickTools.endpoint(Profile.config(links.get(node),1500,false)))){
                                times.put(links.get(node),ms);sampled.put(links.get(node),SystemClock.elapsedRealtime());
                            }
                        }catch(Exception ignored){}
                        if(ms<0)msg(ms==-2?t("DNS не нашёл сервер","DNS lookup failed"):t("Нет ответа по TCP","No TCP response"));
                    }
                    invalidate();
                });
            },"Refract-latency").start();
        }
        void quick(float offset,boolean update){
            int id=update?34:35;
            float bh=QuickTools.buttonHeight(h);
            float y=QuickTools.top(h)+offset+(update?0:bh+QuickTools.GAP),cx=56,cy=y+bh*.35f;
            float press=grow[id],m=2.6f*Math.min(1.1f,press);
            boolean spinning=update?busy:measuring;
            boolean found=delay!=0&&checked.equals(measuredNode());
            boolean done=update&&updated!=0&&SystemClock.uptimeMillis()-updated<1700;
            glass(cx-38-m,y-m,cx+38+m,y+bh+m,Math.min(19,bh*.28f),done?0x80407869:0x82122130);
            canvas.save();
            cx+=driftX;cy+=driftY;y+=driftY;
            float scale=Math.min(1.25f,bh/58f)+press*.07f;canvas.scale(scale,scale,cx,cy);
            if(spinning&&motion){canvas.rotate((SystemClock.uptimeMillis()%850)*360f/850,cx,cy);postInvalidateOnAnimation();}
            ink(done||!update&&found&&delay>0?mint:white);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.85f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            Path path=new Path();
            if(spinning)canvas.drawArc(cx-8,cy-8,cx+8,cy+8,-85,253,false,p);
            else if(done){
                path.moveTo(cx-7,cy);path.lineTo(cx-2,cy+5);path.lineTo(cx+7,cy-5);
                canvas.drawPath(path,p);
            }else if(update){
                for(int n=0;n<2;n++){
                    canvas.drawArc(cx-8,cy-8,cx+8,cy+8,198,138,false,p);
                    path.reset();path.moveTo(cx+3,cy-3);path.lineTo(cx+8,cy-3);path.lineTo(cx+8,cy-8);
                    canvas.drawPath(path,p);canvas.rotate(180,cx,cy);
                }
            }else{
                path.moveTo(cx-10,cy);path.lineTo(cx-5,cy);path.lineTo(cx-2,cy-8);
                path.lineTo(cx+2,cy+8);path.lineTo(cx+5,cy);path.lineTo(cx+10,cy);canvas.drawPath(path,p);
            }
            canvas.restore();
            String text=spinning?t("Жди…","Wait…"):update?(done?t("Готово","Updated"):t("Обновить","Refresh")):
                !found?t("Пинг","Ping"):delay<0?t("Повторить","Retry"):delay+t(" мс"," ms");
            float size=13+press*.5f;p.setTypeface(face);p.setTextSize(size);label(text,cx-Math.min(63,p.measureText(text))/2,y+bh*.69f+6,size,white,63);
        }
        final class PointNode {
            final Book.Entry entry;final String key,title;
            java.net.InetSocketAddress host;
            GeoIndex.City city;String ip="";float x,y;boolean visible,done;
            PointNode(Book.Entry e,int n){entry=e;key=e.keys.get(n);title=e.names.get(n);}
        }
        final ArrayList<PointNode> pins=new ArrayList<>();
        final java.util.concurrent.ExecutorService atlas=java.util.concurrent.Executors.newFixedThreadPool(4);
        volatile GeoIndex index;
        synchronized GeoIndex database()throws Exception{
            if(index==null)try(android.content.res.AssetFileDescriptor fd=getAssets().openFd("city.geo");FileInputStream in=new FileInputStream(fd.getFileDescriptor())){
                index=new GeoIndex(in.getChannel().map(java.nio.channels.FileChannel.MapMode.READ_ONLY,fd.getStartOffset(),fd.getLength()));
            }
            return index;
        }
        Atlas world;
        boolean mapLoading,mapError,dirty=true;
        volatile int revision;
        PointNode chosen;
        double yaw=.25,pitch=.7,spin,goalX,goalY;
        boolean flying,trackingMap,movedMap;
        float zoom=1,goalZoom=1,cx,cy,radius,dragX,dragY,pinch;
        long lastMap,gestureTime;
        int resolved,located;
        void prepareWorld(){
            if(world!=null||mapLoading||mapError)return;
            mapLoading=true;
            atlas.execute(()->{
                try{
                    Atlas ready=new Atlas(getAssets().open("political.bin"));
                    post(()->{world=ready;mapLoading=false;invalidate();});
                }catch(Exception e){post(()->{mapError=true;mapLoading=false;invalidate();});}
            });
        }
        void scanMap(){
            dirty=false;int version=++revision;
            pins.clear();chosen=null;located=resolved=0;
            for(Book.Entry e:book.entries)for(int i=0;i<e.keys.size();i++){
                PointNode n=new PointNode(e,i);pins.add(n);
                if(e==book.active&&i==node)chosen=n;
                atlas.execute(()->{
                    if(version!=revision||isDestroyed())return;
                    try{
                        n.host=QuickTools.endpoint(Profile.config(n.key,1500,false));
                        for(java.net.InetAddress addr:java.net.InetAddress.getAllByName(n.host.getHostString())){
                            if(addr.isLoopbackAddress()||addr.isAnyLocalAddress()||addr.isSiteLocalAddress()||addr.isLinkLocalAddress()||addr.isMulticastAddress())continue;
                            GeoIndex.City place=database().find(addr.getAddress());
                            if(place!=null){n.ip=addr.getHostAddress();n.city=place;break;}
                        }
                    }catch(Exception ignored){}
                    post(()->{
                        if(version!=revision)return;
                        n.done=true;resolved++;if(n.city!=null)located++;
                        if(chosen==n&&!trackingMap){focus(n,false);if(tab==2&&n.host!=null&&!times.containsKey(n.key))probePin(n);}
                        invalidate();
                    });
                });
            }
            if(chosen==null&&!pins.isEmpty())chosen=pins.get(0);
        }
        void focus(PointNode n,boolean close){
            if(n==null||!n.done||n.city==null)return;
            if(!entering||close){entering=false;flyTo(n.city.lon/(2*Math.PI),Atlas.lat(n.city.lat),close?14f:6.6f);}
        }
        void probePin(PointNode n){
            if(n==null||!n.done||n.host==null||tests.isShutdown()||!probing.add(n.key))return;
            tests.execute(()->{
                int delay=-1;try{delay=QuickTools.measure(n.host,true);}catch(Exception ignored){}
                int result=delay;post(()->{probing.remove(n.key);times.put(n.key,result);sampled.put(n.key,SystemClock.elapsedRealtime());invalidate();});
            });
        }
        void selectPin(PointNode n){
            chosen=n;focus(n,true);probePin(n);invalidate();
        }
        void listPins(List<PointNode> source){
            ArrayList<PointNode> list=new ArrayList<>(source);
            String[] labels=new String[list.size()];
            for(int j=0;j<labels.length;j++){
                PointNode n=list.get(j);
                labels[j]=hide?"#"+(pins.indexOf(n)+1):n.title+"\n"+n.entry.label()+" · "+(!n.done?"…":n.city==null?t("Нет координат","Unlocated"):n.city.name+" · "+new Locale("",n.city.code).getDisplayCountry(en?Locale.ENGLISH:new Locale("ru")));
            }
            dialog().setTitle(t("Серверы на карте","Map servers")).setItems(labels,(v,j)->selectPin(list.get(j))).show();
        }
        void mapConnect(){
            if(on){connect();return;}
            if(Tunnel.state!=0||busy||restoring||all||picking||chosen==null)return;
            PointNode n=chosen;int j=n.entry.keys.indexOf(n.key);
            if(!book.entries.contains(n.entry)||j<0){dirty=true;invalidate();return;}
            n.entry.node=j;selectEntry(n.entry);saveSub(subscription);dirty=false;
            focus(n,true);connectSelected();
        }
        int latencyColor(Integer ms){
            return ms==null?0xffb7dfff:ms<0?0xff8593ae:ms<100?0xff74ffdd:ms<220?0xffffce78:0xffff7d91;
        }
        void drawPoint(PointNode n,boolean active){
            int color=latencyColor(times.get(n.key));
            ink(0xff061221);canvas.drawCircle(n.x,n.y,5,p);ink(color);canvas.drawCircle(n.x,n.y,3.7f,p);
            if(n==chosen||active){
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);
                canvas.drawCircle(n.x,n.y,7,p);
                if(active){float f=motion?(SystemClock.uptimeMillis()%1500)/1500f:.4f;
                    p.setColor(mint);p.setAlpha((int)(220*(1-f)*alpha));canvas.drawCircle(n.x,n.y,9+13*f,p);}
            }
        }
        long seenSession;
        final ArrayList<RectF> avoid=new ArrayList<>();
        long entrance,flight;float fromZoom;double fromX,fromY;
        boolean entering;
        int surface=0xff172622,primary=0xff9cf1d5,deep=0xff092f28,muted=0xffb3c9c0;
        float smooth(float v){v=Math.min(1,Math.max(0,v));return v*v*(3-2*v);}
        void flyTo(double x,double y,float z){
            fromX=yaw;fromY=pitch;fromZoom=zoom;
            goalX=fromX+Atlas.wrap(x-fromX);goalY=y;goalZoom=z;
            flight=SystemClock.uptimeMillis();flying=true;spin=0;invalidate();
        }
        void enterMap(){
            entrance=SystemClock.uptimeMillis();entering=true;flying=false;
            spin=0;zoom=1.01f;yaw=-.085;pitch=.08;trackingMap=false;wide=false;mapPress.screen=-1;mapPress.held=false;
            prepareWorld();
        }
        void round(float x,float y,float right,float bottom,float r,int color){
            ink(color);canvas.drawRoundRect(x,y,right,bottom,r,r,p);
            if(!material&&color==surface&&r>0){
                ink(0x67e5f5ff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.95f);
                canvas.drawRoundRect(x,y,right,bottom,r,r,p);
            }
        }
        void centered(String s,float x,float y,float size,int color,float max){
            p.setTextSize(size);p.setTypeface(face);
            label(s,x-Math.min(max,p.measureText(s))*.5f,y,size,color,max);
        }
        final RenderNode cartography=new RenderNode("Political atlas");
        final GlassMotion mapPress=new GlassMotion();
        final RenderNode[] panes=new RenderNode[8];
        final RuntimeShader[] paneShaders=new RuntimeShader[8];
        boolean glassAtlas;
        int panelAt(float x,float y){
            if(y>=h-65)return 7;
            if(y<81)return x>=w-140?1:0;
            if(x>w-70&&y>=h-329&&y<h-215)return 2;
            if(y>=h-247&&y<h-214&&x<172)return 3;
            if(y>=h-210)return y>=h-130?6:x>w-119?5:4;
            return -1;
        }
        // Each pane samples its own crop of the same live vector layer, before UI text.
        void pane(int id,float l,float t,float r,float b,float radius,float shift,int color){
            canvas.save();
            canvas.translate(0,shift);
            if(material){round(l,t,r,b,radius,color);return;}
            boolean pressedHere=mapPress.screen==2&&mapPress.owner==id&&motion;
            float amount=pressedHere?Math.max(0,Math.min(1.12f,mapPress.amount)):0;
            float dx=pressedHere?mapPress.dx*.4f:0,dy=pressedHere?mapPress.dy*.36f:0;
            float ox=Math.min(3,(r-l)*.028f)*amount,oy=Math.min(2.6f,(b-t)*.05f)*amount;
            canvas.translate(dx,dy);l-=ox;r+=ox;t-=oy;b+=oy;
            float rad=Math.min(radius+oy,Math.min(b-t,r-l)/2);
            float px=Math.min(r,Math.max(l,mapPress.x-dx)),py=Math.min(b,Math.max(t,mapPress.y-shift-dy));
            if(glassAtlas){
                if(panes[id]==null){
                    panes[id]=new RenderNode("Refract lens "+id);
                    paneShaders[id]=new RuntimeShader(code);
                }
                RenderNode pane=panes[id];RuntimeShader lens=paneShaders[id];
                int width=(int)Math.ceil((r-l)*d),height=(int)Math.ceil((b-t)*d);
                pane.setPosition(0,0,width,height);
                Canvas layer=pane.beginRecording(width,height);
                try{
                    layer.drawColor(0xff101f2d);
                    layer.translate(-(l+dx)*d,-(t+shift+dy)*d);
                    layer.drawRenderNode(cartography);
                }finally{pane.endRecording();}
                float cr=rad*d;
                lens.setFloatUniform("size",(r-l)*d,(b-t)*d);
                lens.setFloatUniform("offset",0f,0f);
                lens.setFloatUniform("cornerRadii",cr,cr,cr,cr);
                lens.setFloatUniform("finger",(px-l)*d,(py-t)*d);
                lens.setFloatUniform("pressure",amount);
                lens.setFloatUniform("reach",Math.min(142,(b-t)*1.8f)*d);
                lens.setFloatUniform("refractionHeight",Math.min(cr,(16+4*amount)*d));
                lens.setFloatUniform("refractionAmount",-Math.min(rad*1.15f,bend>0?bend:strong?26:12)*(1+.18f*amount)*d);
                lens.setFloatUniform("depthEffect",.18f);
                lens.setFloatUniform("chromaticAberration",disp?(strong?.32f:.1f):0f);
                pane.setRenderEffect(RenderEffect.createRuntimeShaderEffect(lens,"content"));
                Path clip=new Path();clip.addRoundRect(l,t,r,b,rad,rad,Path.Direction.CW);
                canvas.save();canvas.clipPath(clip);canvas.translate(l,t);canvas.scale(1/d,1/d);
                canvas.drawRenderNode(pane);canvas.restore();
            }
            int shadeColor=tint==1?0x04234b:tint==2?0x25153c:tint==3?0x431c09:0x04121f;
            int veil=id==6?0xa567e5c6:((101-opacity*65/100)<<24)|shadeColor;
            ink(veil);canvas.drawRoundRect(l,t,r,b,rad,rad,p);
            ink(white);p.setShader(new LinearGradient(l,t,r,b,new int[]{0x42ffffff,0x08ffffff,0x016bceef,0x2cdbfcff},null,Shader.TileMode.CLAMP));
            canvas.drawRoundRect(l,t,r,b,rad,rad,p);
            if(amount>.001f){
                ink(white);p.setAlpha((int)(52*amount));p.setShader(new RadialGradient(px,py,82,0xffffffff,0x00ffffff,Shader.TileMode.CLAMP));
                canvas.drawRoundRect(l,t,r,b,rad,rad,p);
            }
            ink(white);p.setShader(new LinearGradient(l,t,r,b,new int[]{0xeaffffff,0x36cceeff,0xa0ffffff,0x36bcdae8,0xd2ffffff},null,Shader.TileMode.CLAMP));
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.96f);
            canvas.drawRoundRect(l,t,r,b,rad,rad,p);
        }
        void drawAtlas(){
            glassAtlas=false;
            if(world==null)return;
            String country=chosen!=null&&chosen.done&&chosen.city!=null?chosen.city.code:"";
            if(material||!canvas.isHardwareAccelerated()){
                world.draw(canvas,w,h,cx,cy,yaw,pitch,radius,country,face,en,avoid);return;
            }
            int width=getWidth(),height=Math.round(h*d);
            cartography.setPosition(0,0,width,height);
            Canvas layer=cartography.beginRecording(width,height);
            try{
                layer.drawColor(0xff101f2d);layer.scale(d,d);
                world.draw(layer,w,h,cx,cy,yaw,pitch,radius,country,face,en,avoid);
            }finally{cartography.endRecording();}
            glassAtlas=true;
            canvas.save();canvas.scale(1/d,1/d);canvas.drawRenderNode(cartography);canvas.restore();
        }
        void globe(float off){
            if(!restoring&&!all&&dirty)scanMap();
            long now=SystemClock.uptimeMillis();
            if(mapPress.tick(now,Math.min(40,now-lastMap),motion&&!material))postInvalidateOnAnimation();
            double dt=Math.min(48,now-lastMap)*.001;lastMap=now;
            float u=motion?Math.min(1,(now-entrance)/1430f):1;
            if(entering){
                if(world==null&&!mapError){entrance=now;u=0;}
                float f=smooth((u-.08f)/.92f);
                PointNode n=chosen;
                double tx=.036,ty=.145;
                if(n!=null&&n.done&&n.city!=null){tx=n.city.lon/(2*Math.PI);ty=Atlas.lat(n.city.lat);}
                yaw=-.085+Atlas.wrap(tx+.085)*f-.032*Math.sin(Math.PI*f);
                pitch=.08+(ty-.08)*f+.026*Math.sin(Math.PI*f);
                zoom=(float)Math.exp(Math.log(6.6)*f)*(1+.05f*(float)Math.sin(f*Math.PI));
                if(u>=1)entering=false;
            }else if(flying){
                float v=motion?Math.min(1,(now-flight)/940f):1;
                float f=smooth(v);yaw=fromX+(goalX-fromX)*f;pitch=fromY+(goalY-fromY)*f;
                float dip=(float)Math.min(1.55,Math.hypot(goalX-fromX,goalY-fromY)*fromZoom*1.6);
                zoom=(float)Math.max(1,Math.exp(Math.log(fromZoom)*(1-f)+Math.log(goalZoom)*f-dip*Math.sin(f*Math.PI)));
                if(v==1)flying=false;
            }else if(!trackingMap&&motion){yaw+=spin*dt;spin*=Math.exp(-5*dt);}
            yaw=entering||flying?yaw:Atlas.wrap(yaw);pitch=Math.max(-.49,Math.min(.49,pitch));
            cx=w/2;cy=(h-140)/2;radius=w*zoom;
            canvas.save();
            round(0,-top/d,w,h+120,0,0xff101f2d);
            canvas.clipRect(0,0,w,h);
            PointNode live=null;
            java.net.InetSocketAddress peer=Tunnel.peer;
            avoid.clear();
            for(PointNode n:pins){
                n.visible=false;if(!n.done||n.city==null)continue;
                if(on&&peer!=null&&peer.equals(n.host)&&(live==null||n.entry==book.active&&node<links.size()&&n.key.equals(links.get(node))))live=n;
                n.x=cx+(float)Atlas.wrap(n.city.lon/(2*Math.PI)-yaw)*radius;
                n.y=cy+(float)(pitch-Atlas.lat(n.city.lat))*radius;
                n.visible=n.x>6&&n.x<w-6&&n.y>85&&n.y<h-214;
                if(n.visible)avoid.add(new RectF(n.x-12,n.y-12,n.x+12,n.y+12));
            }
            drawAtlas();
            if(live!=null&&seenSession!=Tunnel.since&&!trackingMap&&!entering){seenSession=Tunnel.since;chosen=live;focus(live,true);}
            if(live!=null&&live.visible&&chosen!=null&&chosen!=live&&chosen.visible){
                Path arc=new Path();arc.moveTo(live.x,live.y);arc.quadTo((live.x+chosen.x)/2,Math.max(86,Math.min(live.y,chosen.y)-52),chosen.x,chosen.y);
                ink(primary);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setPathEffect(new DashPathEffect(new float[]{6,5},motion?-(now%1100)/30f:0));canvas.drawPath(arc,p);p.setPathEffect(null);
            }
            int i=0;
            for(PointNode n:pins)if(n.visible&&n!=chosen&&n!=live){
                float k=smooth((u-.29f-.025f*(i++%9))*4);
                if(k>0){canvas.save();canvas.scale(k,k,n.x,n.y);drawPoint(n,false);canvas.restore();}
            }
            if(live!=null&&live.visible&&live!=chosen)drawPoint(live,true);
            PointNode n=chosen;
            if(n!=null&&n.visible){
                float k=smooth((u-.32f)*3);
                if(k>0){
                    canvas.save();canvas.translate(n.x,n.y-20*(1-k));canvas.scale(k,k);
                    ink(0x5071eed1);canvas.drawCircle(0,0,17,p);
                    ink(0xff0a2326);canvas.drawCircle(0,0,11,p);
                    ink(primary);canvas.drawCircle(0,0,8,p);
                    ink(deep);canvas.drawCircle(0,0,4,p);
                    if(n==live){float ring=motion?now%1600/1600f:.4f;ink(primary);p.setAlpha((int)(190*(1-ring)));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);canvas.drawCircle(0,0,12+ring*16,p);}
                    canvas.restore();
                }
            }
            float slide=1-smooth(u*3.4f);
            pane(0,12,10,w-12,77,32,-slide*90,surface);
            label("Refract Map",34,40,22,white,w-170);
            label(mapError?t("Ошибка карты","Map error"):located+" / "+pins.size()+"  ·  "+(resolved<pins.size()?t("Поиск…","Locating…"):t("по IP","IP locations")),35,60,13,muted,w-155);
            canvas.restore();pane(1,w-136,21,w-24,66,23,-slide*90,selectedColors[colorIndex]);
            for(int j=0;j<3;j++)round(w-120,36+6*j,w-106,38+6*j,1,primary);
            centered(t("Список","List"),w-70,49,15,primary,66);canvas.restore();
            float y=h-210;
            pane(2,w-62,y-112,w-14,y-12,24,0,surface);
            centered("+",w-38,y-80,26,primary,36);centered("−",w-38,y-30,26,primary,36);
            round(w-55,y-63,w-21,y-62,1,0xff3d514a);
            canvas.restore();pane(3,14,y-41,163,y-10,15,0,0xed142622);label("DB-IP  ·  Natural Earth",25,y-21,12,muted,127);
            canvas.restore();float lift=(1-smooth((u-.45f)*2.25f))*163;
            pane(4,12,y,w-12,h-72,30,lift,surface);
            if(n!=null){
                label(hide?"••••":n.title,32,y+32,20,white,w-157);
                String place=hide?"••••":!n.done?"…":n.city==null?t("Место неизвестно","Unknown location"):n.city.name+" · "+new Locale("",n.city.code).getDisplayCountry(en?Locale.ENGLISH:new Locale("ru"));
                label(place,32,y+55,15,primary,w-70);label(hide?"••••":n.ip.isEmpty()?n.entry.label():n.ip,32,y+75,13,muted,w-72);
                Integer ms=times.get(n.key);
                canvas.restore();pane(5,w-112,y+12,w-25,y+48,18,lift,0xff293f39);
                centered(probing.contains(n.key)?"…":ms==null?t("Пинг","Ping"):ms<0?"—":ms+t(" мс"," ms"),w-69,y+35,14,latencyColor(ms),72);
            }else label(t("Добавь подписку","Import a subscription"),32,y+49,20,white,w-60);
            canvas.restore();pane(6,25,y+85,w-25,y+128,22,lift,primary);
            centered(on?t("Отключить","Disconnect"):n==null?t("Добавить","Import"):Tunnel.state==0?t("Подключить","Connect"):"…",cx,y+112,16,deep,w-80);
            canvas.restore();
            pane(7,material?0:7,h-63,material?w:w-7,material?h:h-2,material?0:30,0,surface);
            for(int j=0;j<4;j++){
                float x=(j+.5f)*w/4;
                if(j==2)round(x-w/8+4,h-53,x+w/8-4,h-9,22,material?selectedColors[colorIndex]:0x606bd8c4);
                centered(j==0?t("Главная","Home"):j==1?t("Серверы","Servers"):j==2?t("Карта","Map"):t("Сеанс","Session"),x,h-26,14,j==2?primary:muted,w/4-10);
            }
            canvas.restore();canvas.restore();
            if(resumed&&(entering||flying||motion&&(Math.abs(spin)>.00005||live!=null)))postInvalidateOnAnimation();
        }
        void mapInfo(){                            dialog().setTitle("Refract Map").setMessage(t("Оценка по IP, а не GPS. Для домена используется первый найденный IP с координатами. Метка может указывать на CDN.\n\nПинг по TCP · мятный <100 мс, жёлтый <220 мс, красный ≥220 мс. Голубой — без замера, серый — нет ответа. Дуга соединяет активный и выбранный серверы для сравнения.\n\n","Approximate IP locations, not GPS. First mapped IP per host. May show a CDN. TCP latency: mint <100 ms, yellow <220 ms, red ≥220 ms. Blue: untested. Grey: no response. Arc compares active and selected servers.\n\n")+"DB-IP City Lite 12/2026 · CC BY 4.0\nhttps://db-ip.com/ · Natural Earth").setPositiveButton("OK",null).show();}
        boolean mapTouch(MotionEvent e,float x,float y){
            int a=e.getActionMasked();
            if(a==0){
                trackingMap=section==0&&tab==2;
                if(!trackingMap)return false;
                int panel=panelAt(x,y);
                if(!material&&motion&&panel>=0)mapPress.begin(x,y,panel,2,e.getEventTime());
                else mapPress.screen=-1;
                spin=0;flying=false;entering=false;entrance=0;dragX=x;dragY=y;movedMap=false;pinch=0;gestureTime=e.getEventTime();
            }
            if(!trackingMap)return false;
            if(mapPress.held){
                mapPress.track(x,y);
                if(a==1||a==3||e.getPointerCount()>1)mapPress.release();
                if(a==2&&mapPress.held){movedMap=mapPress.traveled;invalidate();return true;}
                if(a==1&&(mapPress.traveled||panelAt(x,y)!=mapPress.owner))movedMap=true;
            }
            if(a==3){trackingMap=false;invalidate();return true;}
            if(e.getPointerCount()>1){
                movedMap=true;spin=0;
                float dist=(float)Math.hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1));
                if(pinch>1){
                    float old=zoom;zoom=Math.max(1,Math.min(62,zoom*dist/pinch));
                    double ratio=(1./old-1./zoom)/w;
                    yaw+=((e.getX(0)+e.getX(1))/(2*d)-cx)*ratio;
                    pitch-=((e.getY(0)+e.getY(1)-2*top)/(2*d)-cy)*ratio;
                }pinch=dist;
                if(a==6){int j=e.getActionIndex()==0?1:0;dragX=e.getX(j)/d;dragY=(e.getY(j)-top)/d;pinch=0;}
            }else if(a==2){
                float dx=x-dragX,dy=y-dragY;
                if(movedMap||Math.hypot(dx,dy)>4){
                    movedMap=true;
                    double rot=-dx/Math.max(1,radius);yaw+=rot;pitch=Math.max(-.49,Math.min(.49,pitch+dy/Math.max(1,radius)));
                    spin=.55*spin+.45*Math.max(-.6,Math.min(.6,rot*1000/Math.max(8,e.getEventTime()-gestureTime)));
                    dragX=x;dragY=y;gestureTime=e.getEventTime();
                }
            }else if(a==1){
                trackingMap=false;if(e.getEventTime()-gestureTime>95)spin=0;
                if(!movedMap){
                    if(y>=h-65){go(Math.max(0,Math.min(3,(int)(4*x/w))));}
                    else if(y<81){if(pins.isEmpty())open(4);else listPins(pins);}
                    else if(x>w-70&&y>=h-329&&y<h-215)flyTo(yaw,pitch,Math.max(1,Math.min(62,zoom*(y<h-272?1.75f:.57f))));
                    else if(y>=h-247&&y<h-214&&x<172)mapInfo();
                    else if(y>=h-210){
                        if(y>=h-130){if(chosen==null&&!on)open(4);else mapConnect();}
                        else if(chosen!=null){if(x>w-119)probePin(chosen);else focus(chosen,true);}
                    }else{
                        ArrayList<PointNode> near=new ArrayList<>();
                        for(PointNode n:pins)if(n.visible&&Math.hypot(x-n.x,y-n.y)<16)near.add(n);
                        if(near.size()==1)selectPin(near.get(0));else if(!near.isEmpty())listPins(near);
                    }
                }
            }
            invalidate();return true;
        }
        void page(int i,float off){
            alpha=1-Math.min(1,Math.abs(off)*1.3f);
            float y=off*h;
            if(i==0){
                int hour=Calendar.getInstance().get(11);
                label(hour<6?t("Доброй ночи","Good evening"):hour<12?t("Доброе утро","Good morning"):hour<18?t("Добрый день","Good afternoon"):t("Добрый вечер","Good evening"),22,y+h*.22f,18,soft,end-26);
                float save=alpha;
                alpha=save*(1-active);label(t("VPN выключен","VPN off"),19,y+h*.22f+54-active*20,48,white,end-19);
                alpha=save*active;label(t("VPN включён","VPN on"),19,y+h*.22f+54+(1-active)*20,48,white,end-19);alpha=save;
                quick(y,true);quick(y,false);
                label(t("ВРЕМЯ СЕАНСА","SESSION TIME"),22,y+h-244,12,soft,end-25);
                label(time(),19,y+h-198,42,white,end-20);
                row(1,y+h-166,hide&&(on||!imported.isEmpty())?"••••••":on?Tunnel.name:imported.isEmpty()?t("Добавить","Import"):imported.get(node),on?"Xray":imported.isEmpty()?t("Ключ или подписка","Key or subscription"):Uri.parse(links.get(node)).getScheme().toUpperCase(Locale.ROOT),false);
            }else{
                if(i==2){label("Refract Map",22,y+h*.28f,34,white,end-24);alpha=1;return;}
                String title=i==1?t("Серверы","Servers"):i==3?t("Сеанс","Session"):t("Настройки","Settings");
                if(i==1)strip(y+h*.21f-22);else label(title,19,y+h*.21f,38,white,end-22);
                float z=y+h*.21f+38;
                if(i==1){
                    float t=motion?Math.min(1,(SystemClock.uptimeMillis()-switchedSub)/230f):1;
                    canvas.save();canvas.translate(0,12*(1-t)*(1-t));alpha*=.4f+.6f*t;drawServers(z);canvas.restore();if(t<1)postInvalidateOnAnimation();
                }
                if(i==3){
                    glass(18,z,end,z+221,30,0x80112134);
                    label(time(),36,z+54,34,white,end-54);
                    label(t("Время сеанса","Session duration"),36,z+80,14,soft,end-54);
                    label("DNS   "+dns[resolver],36,z+144,21,mint,end-55);
                    label("MTU   "+mtu+"   /   Xray      ›",36,z+187,16,white,end-54);
                }
            }
            alpha=1;
        }
        boolean material=prefs.getBoolean("material3",false);
        int colorIndex=prefs.getInt("accent3",0);
        final int[] accents={0xff9bf2d6,0xffafcbff,0xffd5bbff,0xffffcb95};
        final int[] bases={0xff0d1513,0xff10141c,0xff16121c,0xff1b1510};
        final int[] cards={0xff1c2925,0xff202937,0xff2b2432,0xff30261e};
        final int[] selectedColors={0xff235345,0xff294a76,0xff503d6d,0xff654526};
        RenderNode scene=new RenderNode("Refract"),prior;
        long changeAt;
        int effect;
        float pivotX,pivotY;
        void beginChange(int mode){
            if(!motion||!scene.hasDisplayList()){effect=0;prior=null;return;}
            prior=scene;scene=new RenderNode("Refract");
            changeAt=SystemClock.uptimeMillis();effect=mode;
            pivotX=x0*d;pivotY=top+y0*d;
        }
        void style(boolean next){
            if(material==next)return;
            beginChange(1);material=next;sensor();
            if(material)filmId++;else if(prefs.contains("video"))video(prefs.getString("video",""));
            prefs.edit().putBoolean("material3",next).apply();
            invalidate();
        }
        protected void onDraw(Canvas c){
            int width=getWidth(),height=getHeight();
            if(!c.isHardwareAccelerated()){drawScene(c);return;}
            scene.setPosition(0,0,width,height);
            Canvas frame=scene.beginRecording(width,height);
            try{drawScene(frame);}finally{scene.endRecording();}
            float u=effect==0||!motion?1:Math.min(1,(SystemClock.uptimeMillis()-changeAt)/(speed*1.15f+210));
            if(u>=1||prior==null||prior.getWidth()!=width||prior.getHeight()!=height){
                prior=null;effect=0;c.drawRenderNode(scene);return;
            }
            float t=1-(float)Math.pow(1-u,3);
            Path cut=new Path();
            if(effect==1){
                float radius=(float)Math.hypot(Math.max(pivotX,width-pivotX),Math.max(pivotY,height-pivotY));
                cut.addCircle(pivotX,pivotY,radius*t+1,Path.Direction.CW);
            }else{
                float cx=(22+(w-147)*.625f)*d,cy=top+(h-29)*d;
                if(effect==3)t=1-smooth(u);
                float q=1-t,rad=38*d*q;
                cut.addRoundRect((cx-35*d)*q,(cy-22*d)*q,width*t+(cx+35*d)*q,height*t+(cy+22*d)*q,rad,rad,Path.Direction.CW);
            }
            c.save();
            if(effect!=1)c.scale(1+.035f*t,1+.035f*t,width/2f,height/2f);
            c.drawRenderNode(effect==3?scene:prior);c.restore();
            c.save();c.clipPath(cut);
            if(effect!=1)c.scale(1.09f-.09f*t,1.09f-.09f*t,width/2f,height/2f);
            c.drawRenderNode(effect==3?prior:scene);c.restore();
            postInvalidateOnAnimation();
        }
        void drawScene(Canvas c){
            mint=material?accents[colorIndex]:0xffa4ffe2;
            soft=material?0xffc4cdca:0xffc7dce4;
            primary=material?mint:0xff9cf1d5;
            surface=material?cards[colorIndex]:0xaa0b1923;
            canvas=c;count=0;on=Tunnel.state==2;start=Tunnel.since;if(material||tab==2||wave==null||!motion||rate==0)postInvalidateDelayed(500);
            if(!material&&film==null&&wave==null&&(wall==null||wall.getWidth()!=getWidth()||wall.getHeight()!=getHeight()))wallpaper();
            p.reset();p.setAntiAlias(true);
            updateTone(SystemClock.uptimeMillis());
            p.setColorFilter(saturationProgress==0?wallpaperTone:null);
            if(material)c.drawColor(bases[colorIndex]);else if(tab==2&&section==0&&transition==1)c.drawColor(0xff101f2d);else renderBackground(c);
            p.setColorFilter(null);
            Insets ins=getRootWindowInsets()==null?Insets.NONE:getRootWindowInsets().getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            top=ins.top;
            float realH=getHeight()-top-ins.bottom;
            d=Math.min(getWidth()/386f,realH/578f);
            if(d<=0)return;
            h=realH/d;w=getWidth()/d;end=w-107;
            c.translate(0,top);c.scale(d,d);
            long now=SystemClock.uptimeMillis();
            float frame=Math.min(40,now-last);float k=1-(float)Math.exp(-Math.min(now-last,45)/78f);last=now;
            if(!motion&&!drag)pos=tab;else if(!drag)pos+=(tab-pos)*k;
            active+=((on?1:0)-active)*k;
            push+=((pressed==0?1:0)-push)*k;fade*=1-k*.6f;
            if(!drag&&Math.abs(tab-pos)<.001f)pos=tab;
            ink(material?0:Color.argb(shade*255/100,2,13,25));c.drawRect(0,-top/d,w,h+ins.bottom/d,p);
            ink(((int)(fade*175)<<24)|0x061124);c.drawRect(0,0,w,h,p);
            boolean moving=pager.tick(frame,speed,motion);moving|=touch.tick(now,frame,motion);checkVisible();
            for(int j=0;j<grow.length;j++){
                float goal=motion&&(pressed==j||recent==j&&now<until)?1:0;
                float dt=Math.min(.032f,frame/1000f)/4;
                for(int l=0;l<4;l++){
                    velocity[j]+=((goal-grow[j])*1050-velocity[j]*46)*dt;
                    grow[j]+=velocity[j]*dt;
                }
                if(Math.abs(grow[j]-goal)>.001||Math.abs(velocity[j])>.01)moving=true;
            }
            push=grow[0];
            transition=Math.min(1,transition+frame/(float)speed);
            float progress=1-(float)Math.pow(1-transition,3);
            for(int layer=transition==1?1:0;layer<=1;layer++){
                int shown=layer==0?old:section;
                float shift=(layer==0?-progress:1-progress)*(old<section?1:-1);
                drawingSection=shown;
                if(shown!=0){options(shown,shift);continue;}
                c.saveLayerAlpha(null,(int)(255*(1-Math.abs(shift))));
                c.translate(0,shift*55);
            if(tab==2){alpha=1;globe(0);c.restore();continue;}
            for(int i=0;i<4;i++)if(Math.abs(i-pos)<.78f)page(i,i-pos);
            if(!on&&active<.005f){label("refract.",20,46,26,white,115);
            label("XRAY",132,44,12,soft,49);}
            float g=grow[9]*4;
            glass(end-54-g,9-g,end+g,63+g,27+g,0x65152534);
            for(int j=0;j<3;j++){
                ink(white);float yy=27+9*j;
                c.drawRoundRect(end-38,yy-1,end-16,yy+1,1,1,p);
                c.drawCircle(end-(j==1?22:32),yy,3,p);
            }
            float x=w-53,cy=h/2,q=edge+active*3+push*5;
            hitT=16-push*9;hitB=h-16+push*9;
            glass(x-q,hitT,x+q,hitB,q,Color.argb(50,50,(int)(95+150*active),165));
            x+=driftX;
            float center=cy+16-active*32+driftY;
            if(touch.screen==0&&touch.owner==0&&motion)center+=18*(float)Math.tanh((touch.y-cy)/130f)*Math.max(0,touch.amount);
            ink(on?mint:white);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(3.2f);p.setStyle(Paint.Style.STROKE);
            c.drawArc(x-15,center-15,x+15,center+15,-53,286,false,p);
            c.drawLine(x,center-19,x,center-2,p);
            label(on?"ON":"OFF",x-(on?9:13),center+44,12,on?mint:white,32);
            for(int j=0;j<4;j++){
                float amount=Math.max(0,1-Math.abs(j-pos)),yy=h-105+j*16;
                ink(amount>.5?white:0x65ffffff);
                c.drawRoundRect(x-2,yy-2-4*amount,x+2,yy+2+4*amount,2,2,p);
            }
            if(!on&&!Tunnel.status.isEmpty()&&tab==0)label(Tunnel.status,21,h-64,13,soft,end-28);
            float unit=(end-26)/4,ty=h-52;
            glass(18,ty,end,ty+46,23,0x98112132);
            float left=22+Math.max(0,Math.min(3,pos))*unit;
            ink(material?selectedColors[colorIndex]:0x5377eed7);canvas.drawRoundRect(left,ty+4,left+unit,ty+42,19,19,p);
            for(int j=0;j<4;j++){
                String name=j==0?t("Главная","Home"):j==1?t("Серверы","Servers"):j==2?t("Карта","Map"):t("Сеанс","Session");
                float size=Math.min(13,unit/5.25f);p.setTextSize(size);p.setTypeface(face);
                label(name,22+j*unit+(unit-p.measureText(name))/2,ty+28,size,tab==j?mint:white,unit);
            }
            island(k);c.restore();}
            if(moving||transition<1||now<until)postInvalidateOnAnimation();
            if((!drag&&tab!=pos)||Math.abs(active-(on?1:0))>.001||fade>.001)postInvalidateOnAnimation();
            else if(on)postInvalidateDelayed(1000-(SystemClock.elapsedRealtime()-start)%1000);
        }
        boolean wide;
        float expansion;
        final RectF pill=new RectF();
        final Runnable shrink=()->{wide=false;invalidate();};
        String flow(long n){
            return String.format(Locale.US,n>=1048576?"%.1f МБ/с":"%.0f КБ/с",n>=1048576?n/1048576.:n/1024.);
        }
        void island(float k){
            if(!on)wide=false;
            float target=wide?1:0;
            expansion=motion?expansion+(target-expansion)*k:target;
            if(Math.abs(target-expansion)<.003f)expansion=target;else postInvalidateOnAnimation();
            float f=expansion,show=motion?active:on?1:0;
            if(show<.005f){pill.setEmpty();return;}
            float right=end-65+65*f,left=16,mid=(left+right)/2;
            float width=(right-left)*(.72f+.28f*show)+grow[6]*5;
            float top=14-24*(1-show),bottom=top+44+112*f;
            pill.set(mid-width/2,top,mid+width/2,bottom);
            float a=alpha;alpha*=show;
            ink(material?cards[colorIndex]:0xff020405);canvas.drawRoundRect(pill,22+6*f,22+6*f,p);
            ink(material?0:0x60788591);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.85f);canvas.drawRoundRect(pill,22+6*f,22+6*f,p);
            float x=pill.left+18,y=top+22;
            float level=(float)Math.min(1,Math.log1p(Tunnel.rate/1024.)/8);
            for(int j=0;j<5;j++){
                float v=3+(2+9*level)*(.55f+.45f*(float)Math.sin(j*1.75+(motion?SystemClock.uptimeMillis()*.009:0)));
                ink(mint);canvas.drawRoundRect(x+j*4,y-v,x+j*4+2.4f,y+v,2,2,p);
            }
            label(flow(Tunnel.rate),x+29,y+5,15,white,width-79);
            float cx=pill.right-20,dir=1-2*f;
            ink(soft);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(cx-4,y-2*dir,cx,y+2*dir,p);canvas.drawLine(cx,y+2*dir,cx+4,y-2*dir,p);
            if(f>.02f){
                canvas.save();canvas.clipRect(pill.left+5,top+44,pill.right-5,bottom-7);
                alpha*=f;
                float col=(width-36)/2;
                label("↓  "+t("Приём","Down"),x,top+69,13,mint,col-4);
                label("↑  "+t("Отдача","Up"),x+col,top+69,13,soft,col-4);
                label(flow(Tunnel.down),x,top+94,17,white,col-4);
                label(flow(Tunnel.up),x+col,top+94,17,white,col-4);
                ink(0x38ffffff);p.setStrokeWidth(1);canvas.drawLine(x,top+110,pill.right-18,top+110,p);
                label(t("За сеанс","Session"),x,top+136,14,soft,col-4);
                label(bytes(Tunnel.totalBytes),x+col,top+136,15,white,col-4);
                canvas.restore();
            }
            alpha=a;
            if(on&&motion&&Tunnel.rate>0)postInvalidateOnAnimation();
        }
        int hit(float x,float y){
            if(section!=0){
                for(int i=10;i<targets.length;i++)if(targets[i]!=null&&targets[i].contains(x,y))return i;
                return -1;
            }
            if(on&&pill.contains(x,y))return 6;
            if(wide)return 6;
            if(x>=18&&x<end&&y>=h-52&&y<=h-5)return 25+Math.min(3,(int)((x-18)*4/(end-18)));
            if(x>=end-54&&x<=end&&y>=9&&y<=63)return 9;
            if(x>w-56-edge&&x<w-50+edge&&y>16&&y<h-16)return 0;
            if(x<18||x>end)return -1;
            if(tab==0&&Math.abs(pos)<.04f){
                int shortcut=QuickTools.hit(x,y,h);
                if(shortcut>=0)return shortcut;
            }
            if(tab==3&&Math.abs(pos-3)<.04f&&y>=h*.21f+38&&y<=h*.21f+259)return 8;
            if(tab==0&&y>=h-166&&y<=h-90)return 1;
            float z=y-h*.21f-38;
            if(tab==1&&z>=-60&&z<=-14)return x>=end-46?37:x<52?38:x>end-88?39:19;
            if(tab==1&&Math.abs(pos-1)<.04f&&Math.abs(pager.position-pager.target)<.035f&&ServerPager.pingHit(z,links.size()))return 36;
            if(tab==1&&imported.size()>3&&z>=264&&z<=309&&x>=117)return 15;
            if(z<0||z%88>76)return -1;
            int j=(int)(z/88);
            return tab==1&&j<3&&Math.abs(pager.position-pager.target)<.035f&&(cursor+j<imported.size()||imported.isEmpty()&&j==0)?2+j:-1;
        }
        void go(int i){
            int previous=tab;tab=Math.max(0,Math.min(3,i));
            if(tab==2&&previous!=2){beginChange(2);pos=2;enterMap();}
            if(previous==2&&tab!=2){beginChange(3);trackingMap=false;pos=tab;}
            if(Build.VERSION.SDK_INT>=35)setRequestedFrameRate(tab==2&&motion?120f:0f);
            invalidate();
        }
        void tap(int id){
            if(id<0)return;
            if(section==0&&id==6){wide=!wide;removeCallbacks(shrink);if(wide)postDelayed(shrink,5500);invalidate();return;}
            if((all||restoring)&&id!=0)return;
            if(section==0&&id>=25&&id<=28){go(id-25);return;}
            if(section==0&&(id==19||id>=37)){
                if(busy)return;
                if(id==37){open(4);confirm();}
                else if(id==19)manage();else choose(id==38?-1:1);
                return;
            }
            if(buzz&&id!=5&&id!=6&&id!=7&&id!=8)performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if(id==9){open(1);return;}
            if(id==10){back();return;}
            if(section==0&&id==34){refreshList();return;}
            if(section==0&&id==35){probe();return;}
            if(section==0&&id==36){checkPage(true);invalidate();return;}
            if(section>=13&&id>=30&&id<=32){if(section!=id-17)open(id-17);return;}
            if(section==2&&id>=20){
                if(id<=21)style(id==21);
                else if(id<=25){if(colorIndex!=id-22)beginChange(1);colorIndex=id-22;prefs.edit().putInt("accent3",colorIndex).apply();}
                else if(id<=28){edge=new int[]{27,34,39}[id-26];prefs.edit().putInt("edge",edge).apply();}
                return;
            }
            if(section!=0&&id>=20){
                int k=id-20;
                SharedPreferences.Editor change=prefs.edit();
                if(section==12){
                    if(k>=4&&k<=6){rate=k-4;change.putInt("waveRate",rate);}
                    else if(k<9){
                        stopFilm(true);generation++;photo=null;theme=k<4?k+2:k-7;
                        change.remove("photo").putInt("theme",theme);
                        if(theme<2){wave=null;refresh();}else loadWaves();
                    }
                }
                if(section==11){profile=k;change.putInt("client3",profile);if(book.active!=null&&Objects.equals(pending,subscription)){book.active.profile=k;saveSub(subscription);}}
                if(section==3){speed=new int[]{180,290,420}[k];change.putInt("speed",speed);}
                if(section==5){if(k<3){resolver=k;change.putInt("resolver",resolver);}else{mtu=new int[]{1280,1400,1500}[k-3];change.putInt("mtu",mtu);}}
                if(section==6)setting(k==4?0:3);
                if(section==7){
                    if(id>=26){shade=(id-26)*10;change.putInt("shade",shade);}
                    else{edge=new int[]{27,34,39}[k];change.putInt("edge",edge);}
                }
                if(section==8){timeout=new int[]{8,15,30,60}[k];change.putInt("timeout",timeout);}
                change.apply();invalidate();return;
            }
            if(section==0&&id==15){
                int n=ServerPager.pages(imported.size());
                pager.target=ServerPager.bound((int)((x0-124)*n/(end-129)),imported.size());
                cursor=pager.target*3;pager.velocity=0;invalidate();return;
            }
            if(id>=11){setting(id-11);return;}
            if(id==0&&section==0&&tab==2&&chosen!=null){mapConnect();return;}
            if(id==0){originX=x0*d/getWidth();originY=(top+y0*d)/getHeight();connect();return;}
            if(id==1){if(imported.isEmpty())open(4);else go(1);}
            if(id>=2&&id<=4){if(imported.isEmpty()){open(4);return;}if(cursor+id-2>=links.size())return;if(Tunnel.state!=0){msg(t("Сначала отключи VPN","Disconnect first"));return;}node=cursor+id-2;saveSub(subscription);go(0);}
            if(id==5)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),5);
            if(id==6)strong=!strong;
            if(id==7)en=!en;
            if(id==8){if(section==0&&tab==3)open(15);else open(12);return;}
            prefs.edit().putInt("theme",theme).putInt("node",imported.isEmpty()?node:0).putBoolean("strong",strong).putBoolean("en",en).apply();
        }
        public boolean onTouchEvent(android.view.MotionEvent e){
            float x=e.getX()/d,y=(e.getY()-top)/d,dy=y0-y;
            if(d<=0)return false;
            int action=e.getActionMasked();
            if(mapTouch(e,x,y))return true;
            if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_CANCEL){removeCallbacks(hold);
                touch.release();touch.traveled=true;finishSwipe(true);recent=-1;invalidate();return true;
            }
            if(action==MotionEvent.ACTION_DOWN){
                touch.begin(x,y,hit(x,y),section,e.getEventTime());
            }else if(!touch.held)return true;
            else{
                touch.track(x,y);
                if(action==MotionEvent.ACTION_UP)touch.release();
            }
            if(section==0&&touch.pull(e.getEventTime())){
                if(action==MotionEvent.ACTION_UP)finishSwipe(true);
                invalidate();return true;
            }
            if(action==0){
                finishSwipe(true);
                if(section==0&&tab==1&&Math.abs(pos-1)<.06f&&imported.size()>3&&x<end+10&&y>66&&y<h-64)
                    tracker=VelocityTracker.obtain();
            }
            if(action==1||action==3)removeCallbacks(hold);if(tracker!=null)tracker.addMovement(e);
            float dx=x0-x;
            if((action==1||action==2)&&axis==0&&section==0){
                if(tracker!=null&&ServerPager.horizontal(dx,dy)){
                    touch.screen=-1;axis=1;pager.begin();pressed=recent=-1;
                }else if(Math.abs(dy)>9&&Math.abs(dy)>=Math.abs(dx)){axis=2;touch.screen=-1;}
            }
            if(axis==1&&(action==2||action==1)){
                pager.move(dx/stride(),imported.size());
                if(action==1)finishSwipe(false);
                invalidate();return true;
            }
            switch(action){
                case 0:x0=x;y0=y;pressed=hit(x,y);removeCallbacks(hold);if(touch.held&&!touch.traveled&&section==0&&tab==1&&pressed>=2&&pressed<=4)postDelayed(hold,500);recent=pressed;until=SystemClock.uptimeMillis()+110;drag=false;break;
                case 2:
                    if(section==7&&pressed>=26&&pressed<=33&&Math.abs(dy)<20){
                        pressed=Math.max(26,Math.min(33,26+(int)((x-27)*8/(w-54))));
                        shade=(pressed-26)*10;invalidate();break;
                    }
                    if(axis==2||section!=0&&Math.abs(dy)>9)drag=true;
                    if(drag||Math.abs(x-x0)>11)pressed=-1;
                    if(drag&&section==0)pos=Math.max(0,Math.min(3,tab+Math.max(-1,Math.min(1,dy/(h*.73f)))));
                    break;
                case 1:
                    if(drag||axis==2){if(section==0&&Math.abs(dy)>h*.09f)go(tab+(dy>0?1:-1));}
                    else if((section!=0||Math.abs(dx)<12&&Math.abs(dy)<12)&&pressed==hit(x,y))tap(pressed);
                    finishSwipe(false);break;
                case 3:finishSwipe(true);break;
            }
            invalidate();return true;
        }
    }
}
