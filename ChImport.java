package app.refract.vpn;
import java.util.*;
import java.net.*;
import java.lang.reflect.*;

final class ChImport {
    String title="",usage="",expiry="",engine="Refract";
    final ArrayList<String> notes=new ArrayList<>();
    final LinkedHashSet<String> urls=new LinkedHashSet<>();
    static Object instance(String n)throws Exception{
        return Class.forName("slop.miho.chumpy.sub."+n).getField("INSTANCE").get(null);
    }
    static Object call(Object o,String n,Class<?>[] sig,Object... args)throws Exception{
        return o.getClass().getMethod(n,sig).invoke(o,args);
    }
    static String value(Object o,String k)throws Exception{
        Object v=call(o,"get"+k,new Class<?>[0]);return v==null?"":v.toString();
    }
    static String safe(String x){
        if(x==null)return "";
        String s=x.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
        if(s.contains("://")||s.contains("token=")||s.contains("pbk=")||s.matches(".*[a-zA-Z0-9_=-]{32,}.*"))return "•••";
        return s.substring(0,Math.min(160,s.length()));
    }
    void note(String s){
        s=safe(s);if(!s.isEmpty()&&!notes.contains(s)&&notes.size()<12)notes.add(s);
    }
    static boolean local(String host){
        return host==null||host.isEmpty()||host.equals("0.0.0.0")||host.startsWith("127.")||host.equalsIgnoreCase("localhost")||host.equals("::")||host.equals("::1")||host.equals("[::1]");
    }
    void noticeFrom(String link){
        try{
            int h=link.indexOf('#');
            if(h>=0)note(Profile.decode(link.substring(h+1).replace("+","%20")));
        }catch(Exception ignored){}
    }
    void headers(Map<String,List<String>> h,String raw){
        try{
            Object meta=call(instance("SubscriptionHeaders"),"parseResponse$app",new Class<?>[]{Map.class,String.class},h,raw);
            title=safe(value(meta,"Title"));note(value(meta,"Announcement"));
            long exp=Long.parseLong(value(meta,"ExpireEpochSeconds"));
            if(exp>0&&exp<32503680000L)expiry=new java.text.SimpleDateFormat("dd.MM.yyyy",Locale.US).format(new Date(exp*1000));
            double total=Double.parseDouble(value(meta,"TotalBytes"));
            double used=Double.parseDouble(value(meta,"UploadBytes"))+Double.parseDouble(value(meta,"DownloadBytes"));
            if(total>0)usage=String.format(Locale.US,"Осталось %.2f GB",Math.max(0,total-used)/1e9);else if(used>0)usage=String.format(Locale.US,"Расход %.2f GB",used/1e9);
        }catch(Exception|LinkageError ignored){}
    }
    void entity(Object o)throws Exception{
        String host=value(o,"Server"),name=value(o,"Remarks");
        if(local(host)){note(name);return;}
        String proto=value(o,"Type").toLowerCase(Locale.ROOT);
        if(!proto.equals("vless")&&!proto.equals("trojan"))return;
        String link=value(o,"SourceLink");
        if(link.startsWith(proto+"://")){urls.add(link);return;}
        if(host.contains(":")&&!host.startsWith("["))host="["+host+"]";
        if(!host.matches("[A-Za-z0-9_.:\\[\\]-]+"))return;
        StringBuilder q=new StringBuilder(proto+"://"+Subscription.enc(value(o,"Password"))+"@"+host+":"+value(o,"ServerPort")+"?type="+Subscription.enc(value(o,"Network")));
        for(String pair:new String[]{"Security:security","Flow:flow","PublicKey:pbk","ShortId:sid","Sni:sni","Fingerprint:fp","ServiceName:serviceName","SpiderX:spx","Mode:mode","Authority:authority","Host:host","Path:path","Alpn:alpn"}){
            String[] parts=pair.split(":");Subscription.param(q,parts[1],value(o,parts[0]));
        }
        urls.add(q+"#"+Subscription.enc(name));
    }
    Collection<String> parse(String raw,Map<String,List<String>> h)throws Exception{
        String decoded=raw;
        try{
            Object parser=instance("SubscriptionParser");
            String text=(String)call(parser,"decodeBody$app",new Class<?>[]{String.class},raw);
            if(text!=null&&!text.isEmpty())decoded=text;
            headers(h,decoded);
            List<?> entries=(List<?>)call(parser,"parse",new Class<?>[]{String.class},raw);
            engine="Chumpy";
            for(Object entry:entries){
                if(urls.size()>=3000)break;
                try{entity(entry);}catch(Exception ignored){}
            }
        }catch(Exception|LinkageError ignored){}
        try{
            List<String> simple=Subscription.parse(decoded);
            if(urls.isEmpty())urls.addAll(simple);
        }catch(Subscription.Problem e){
            if(urls.isEmpty()&&notes.isEmpty())urls.addAll(Subscription.parse(raw));
        }
        return urls;
    }
}
