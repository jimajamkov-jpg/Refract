package app.refract.vpn;
import java.net.URI;
import java.util.*;

final class ClientProfile {
    static String domain(URI uri){return uri.getHost().toLowerCase(Locale.ROOT);}
    static String scope(URI uri){return domain(uri)+":"+(uri.getPort()==-1?443:uri.getPort());}
    static String client(int profile){return new String[]{"Refract/0.20.1","Happ/4.0.1","INCY/4.11.2"}[profile];}
    static String agent(int profile,boolean extended){
        String base=client(profile);
        return !extended?base:base+"/Android"+(profile==0?"":"/Refract/0.20.1");
    }
    static String ascii(String s){return s.replaceAll("[^ -~]","").trim();}
    static Map<String,String> headers(boolean share,boolean meta,String id,String version,String model,String lang){
        Map<String,String> h=new LinkedHashMap<>();
        if(share&&!id.isEmpty()){h.put("x-hwid",id);h.put("X-Device-ID",id);}
        if(meta){
            h.put("x-device-os","Android");
            h.put("x-ver-os",ascii(version));
            h.put("x-device-model",ascii(model));
            h.put("x-device-locale",ascii(lang));
        }
        return h;
    }
}
