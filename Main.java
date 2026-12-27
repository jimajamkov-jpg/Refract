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
                    screen.wave=null;screen.photo=img;screen.refresh();
                });
            }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Не удалось открыть фото",0).show());}
        }).start();
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==22){if(result==RESULT_OK&&screen.launch!=null)startForegroundService(screen.launch);return;}
        if(request==23){if(result==RESULT_OK&&data!=null&&data.getData()!=null)screen.selectFont(data.getData());return;}
        if(result==RESULT_OK && data!=null && data.getData()!=null){
            Uri uri=data.getData();
            try{getContentResolver().takePersistableUriPermission(uri,1);}catch(Exception ignored){}
            load(uri);
        }
    }
    protected void onDestroy(){if(screen!=null){screen.decoder.shutdownNow();screen.disk.shutdown();screen.tests.shutdownNow();}super.onDestroy();}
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
        void connect(){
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
            RefractTile.current=e==null?null:new TileProfile(links.get(node),imported.get(node));invalidate();
        }
        void saveSub(java.net.URI ignored){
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
        AlertDialog.Builder dialog(){return new AlertDialog.Builder(Main.this,android.R.style.Theme_Material_Dialog_Alert);}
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
            if(s==11)origin=section;
            old=section;section=s;transition=motion?0:1;lastToggle=-1;Arrays.fill(targets,null);invalidate();
        }
        void back(){if(section!=0)open(section==11?origin:section==10?4:section==9?0:(section==7||section==12)?2:section==6||section==8?4:section==1?0:1);else if(tab!=0)go(0);else finish();}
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
                    ink(0x40b8fcf0);canvas.drawRoundRect(x+1,y+5,x+unit-1,y+gap-5,18,18,p);
                    ink(0x68ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);canvas.drawRoundRect(x+1,y+5,x+unit-1,y+gap-5,18,18,p);
                }
                float size=16+grow[id];p.setTypeface(face);p.setTextSize(size);
                label(values[i],x+(unit-Math.min(unit-14,p.measureText(values[i])))*.5f,y+gap/2+6,size,i==chosen?mint:soft,unit-14);
            }
        }
        void layout(int s,float y){
            gap=Math.max(47,Math.min(64,(h-293)/6));
            float a=160+y,b=a+gap*2+43,c=b+gap*2+43;
            String appearance=t("Оформление","Appearance"),control=t("Управление","Controls"),spoof=t("Спуффер","Spoofer");
            if(s==1){
                group(t("ПОДКЛЮЧЕНИЕ","CONNECTION"),a,3);
                line(11,a,t("Подписки","Subscriptions"),""+imported.size(),2);
                line(12,a+gap,spoof,clients[profile],2);
                line(13,a+2*gap,t("Сеть","Network"),"Xray",2);
                b+=gap;
                group(t("ПРИЛОЖЕНИЕ","APPLICATION"),b,3);
                line(14,b,appearance,"",2);line(15,b+gap,control,"",2);
                line(16,b+gap*2,t("Язык","Language"),en?"English":"Русский",2);
                label("Refract   /   0.20.1 Alpha",27,b+gap*3+29,13,soft,w-55);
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
                line(12,a,busy?t("Загрузка…","Loading…"):t("Из буфера обмена","From clipboard"),"HTTPS / VLESS / Trojan",2);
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
                group(t("ОБОИ","WALLPAPER"),a,2);line(11,a,t("Выбрать фото","Choose photo"),"",2);line(13,a+gap,t("Выбрать фон","Wallpaper"),photo!=null?t("Фото","Photo"):waveNames()[theme],2);
                group(t("МАТЕРИАЛ И ТЕКСТ","MATERIAL AND TYPE"),b,3);
                toggle(12,b,t("Сильное преломление","Strong refraction"),strong);
                line(15,b+gap,t("Стекло и кнопка","Glass and button"),"",2);
                line(14,b+gap*2,t("Шрифт","Font"),face==base?"Inter":t("Вернуть Inter","Restore Inter"),2);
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
            String[] titles={"",t("Настройки","Settings"),t("Оформление","Appearance"),t("Управление","Controls"),t("Подписки","Subscriptions"),t("Сеть","Network"),t("Подтверждение","Confirm"),t("Экран","Display"),t("Загрузка","Downloads"),t("Без TLS","No TLS"),t("Ответ провайдера","Provider response"),t("Спуффер","Spoofer"),t("Обои","Wallpaper")};
            label(titles[s],20,111+y,34,white,w-40);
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
                String raw=clip.getItemAt(0).getText().toString().trim();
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
            if(section==1){if(j==5)tap(7);else open(new int[]{4,11,5,2,3}[j]);return;}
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
                if(j==0)buzz=!buzz;if(j==1)motion=!motion;
                prefs.edit().putBoolean("buzz",buzz).putBoolean("motion",motion).apply();
            }
            if(section==4){if(j==3)open(8);
                if(j==0){open(11);return;}if(j==4){open(10);return;}
                if(j==1&&!busy)confirm();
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
            float unit=Math.max(getWidth()/540f,getHeight()/960f);
            drift.setScale(unit*2/3,unit*2/3);
            drift.postTranslate((getWidth()-540*unit)/2+unit*(-212+128*(float)Math.sin(.76*phase)),
                (getHeight()-960*unit)/2+unit*(-285+176*(float)Math.cos(.87*phase)));
            bg.setLocalMatrix(drift);
            p.setShader(bg);c.drawPaint(p);p.setShader(null);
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
            shader.setInputShader("content",bg);
            shader.setFloatUniform("size",rect.width()*d,rect.height()*d);
            shader.setFloatUniform("offset",-l*d,-y*d-top);
            shader.setFloatUniform("finger",fx*d,fy*d+top);
            shader.setFloatUniform("pressure",strength);
            shader.setFloatUniform("reach",reach*d);
            float rad=radius*d;
            shader.setFloatUniform("cornerRadii",rad,rad,rad,rad);
            shader.setFloatUniform("refractionHeight",Math.min(rad,(16+strength*4)*d));
            shader.setFloatUniform("refractionAmount",-(strong?26:11)*(1+.22f*strength)*d);
            shader.setFloatUniform("depthEffect",.15f);
            shader.setFloatUniform("chromaticAberration",disp?(strong?.36f:.08f):0f);
            canvas.save();canvas.translate(0,-top/d);canvas.scale(1/d,1/d);
            ink(white);p.setShader(shader);p.setColorFilter(wallpaperTone);
            canvas.drawRoundRect(l*d,y*d+top,r*d,b*d+top,rad,rad,p);p.setColorFilter(null);canvas.restore();
            if(this.tint!=0){ink(this.tint==1?0x352399ff:this.tint==2?0x459560ee:0x42ea8532);canvas.drawRoundRect(rect,radius,radius,p);}ink(tint);canvas.drawRoundRect(rect,radius,radius,p);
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
                    label("#"+(item+1),l+19,y+56,13,soft,42);latency(item,l,y,r);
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
                String title=i==1?t("Серверы","Servers"):i==2?t("Сеанс","Session"):t("Настройки","Settings");
                if(i==1)strip(y+h*.21f-22);else label(title,19,y+h*.21f,38,white,end-22);
                float z=y+h*.21f+38;
                if(i==1){
                    float t=motion?Math.min(1,(SystemClock.uptimeMillis()-switchedSub)/230f):1;
                    canvas.save();canvas.translate(0,12*(1-t)*(1-t));alpha*=.4f+.6f*t;drawServers(z);canvas.restore();if(t<1)postInvalidateOnAnimation();
                }
                if(i==2){
                    glass(18,z,end,z+221,30,0x80112134);
                    label(time(),36,z+54,34,white,end-54);
                    label(t("Время сеанса","Session duration"),36,z+80,14,soft,end-54);
                    label("DNS   "+dns[resolver],36,z+144,21,mint,end-55);
                    label("MTU   "+mtu+"   /   Xray",36,z+187,16,white,end-54);
                }
            }
            alpha=1;
        }
        protected void onDraw(Canvas c){
            canvas=c;count=0;on=Tunnel.state==2;start=Tunnel.since;if(wave==null||!motion||rate==0)postInvalidateDelayed(500);
            if(wave==null&&(wall==null||wall.getWidth()!=getWidth()||wall.getHeight()!=getHeight()))wallpaper();
            p.reset();p.setAntiAlias(true);
            updateTone(SystemClock.uptimeMillis());
            p.setColorFilter(wallpaperTone);
            if(wave!=null)drawWaves(c);else c.drawBitmap(wall,0,0,p);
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
            if(!drag)pos+=(tab-pos)*k;
            active+=((on?1:0)-active)*k;
            push+=((pressed==0?1:0)-push)*k;fade*=1-k*.6f;
            if(!drag&&Math.abs(tab-pos)<.001f)pos=tab;
            ink(Color.argb(shade*255/100,2,13,25));c.drawRect(0,-top/d,w,h+ins.bottom/d,p);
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
            for(int i=0;i<3;i++)if(Math.abs(i-pos)<.78f)page(i,i-pos);
            label("refract.",20,46,26,white,115);
            label("XRAY",132,44,12,soft,49);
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
            for(int j=0;j<3;j++){
                float amount=Math.max(0,1-Math.abs(j-pos)),yy=h-97+j*16;
                ink(amount>.5?white:0x65ffffff);
                c.drawRoundRect(x-2,yy-2-4*amount,x+2,yy+2+4*amount,2,2,p);
            }
            label(on?t("Туннель запущен","Tunnel active"):Tunnel.state!=0?"Xray…":Tunnel.status.isEmpty()?t("VPN выключен","VPN off"):Tunnel.status,21,h-36,14,soft,end-87);
            label("0"+(tab+1)+" / 03",end-59,h-36,13,white,60);
            c.restore();}
            if(moving||transition<1||now<until)postInvalidateOnAnimation();
            if((!drag&&tab!=pos)||Math.abs(active-(on?1:0))>.001||fade>.001)postInvalidateOnAnimation();
            else if(on)postInvalidateDelayed(1000-(SystemClock.elapsedRealtime()-start)%1000);
        }
        int hit(float x,float y){
            if(section!=0){
                for(int i=10;i<targets.length;i++)if(targets[i]!=null&&targets[i].contains(x,y))return i;
                return -1;
            }
            if(x>=end-54&&x<=end&&y>=9&&y<=63)return 9;
            if(x>w-56-edge&&x<w-50+edge&&y>16&&y<h-16)return 0;
            if(x<18||x>end)return -1;
            if(tab==0&&Math.abs(pos)<.04f){
                int shortcut=QuickTools.hit(x,y,h);
                if(shortcut>=0)return shortcut;
            }
            if(tab==0&&y>=h-166&&y<=h-90)return 1;
            float z=y-h*.21f-38;
            if(tab==1&&z>=-60&&z<=-14)return x>=end-46?37:x<52?38:x>end-88?39:19;
            if(tab==1&&Math.abs(pos-1)<.04f&&Math.abs(pager.position-pager.target)<.035f&&ServerPager.pingHit(z,links.size()))return 36;
            if(tab==1&&imported.size()>3&&z>=264&&z<=309&&x>=117)return 15;
            if(z<0||z%88>76)return -1;
            int j=(int)(z/88);
            return tab==1&&j<3&&Math.abs(pager.position-pager.target)<.035f&&(cursor+j<imported.size()||imported.isEmpty()&&j==0)?2+j:-1;
        }
        void go(int i){tab=Math.max(0,Math.min(2,i));invalidate();}
        void tap(int id){
            if(id<0)return;
            if((all||restoring)&&id!=0)return;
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
            if(section!=0&&id>=20){
                int k=id-20;
                SharedPreferences.Editor change=prefs.edit();
                if(section==12){
                    if(k>=4&&k<=6){rate=k-4;change.putInt("waveRate",rate);}
                    else if(k<9){
                        generation++;photo=null;theme=k<4?k+2:k-7;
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
            if(id==0){connect();return;}
            if(id==1){if(imported.isEmpty())open(4);else go(1);}
            if(id>=2&&id<=4){if(imported.isEmpty()){open(4);return;}if(cursor+id-2>=links.size())return;if(Tunnel.state!=0){msg(t("Сначала отключи VPN","Disconnect first"));return;}node=cursor+id-2;saveSub(subscription);go(0);}
            if(id==5)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),5);
            if(id==6)strong=!strong;
            if(id==7)en=!en;
            if(id==8){open(12);return;}
            prefs.edit().putInt("theme",theme).putInt("node",imported.isEmpty()?node:0).putBoolean("strong",strong).putBoolean("en",en).apply();
        }
        public boolean onTouchEvent(android.view.MotionEvent e){
            float x=e.getX()/d,y=(e.getY()-top)/d,dy=y0-y;
            if(d<=0)return false;
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_CANCEL){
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
            if(tracker!=null)tracker.addMovement(e);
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
                case 0:x0=x;y0=y;pressed=hit(x,y);recent=pressed;until=SystemClock.uptimeMillis()+110;drag=false;break;
                case 2:
                    if(section==7&&pressed>=26&&pressed<=33&&Math.abs(dy)<20){
                        pressed=Math.max(26,Math.min(33,26+(int)((x-27)*8/(w-54))));
                        shade=(pressed-26)*10;invalidate();break;
                    }
                    if(axis==2||section!=0&&Math.abs(dy)>9)drag=true;
                    if(drag||Math.abs(x-x0)>11)pressed=-1;
                    if(drag&&section==0)pos=Math.max(0,Math.min(2,tab+Math.max(-1,Math.min(1,dy/(h*.73f)))));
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
