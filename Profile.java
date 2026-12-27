package app.refract.vpn;
import java.util.*;import org.json.*;
final class Profile {
    static JSONObject obj(Object... a)throws Exception{
        JSONObject v=new JSONObject();
        for(int i=0;i<a.length;i+=2)v.put((String)a[i],a[i+1]);
        return v;
    }
    static String decode(String x)throws Exception{return java.net.URLDecoder.decode(x.replace("+","%2B"),"UTF-8");}
    static String arg(Map<String,String> u,String key,String fallback){
        String s=u.get(key.toLowerCase(Locale.ROOT));return s==null||s.isEmpty()?fallback:s;
    }
    static String config(String link,int mtu,boolean sniff)throws Exception{
        String raw=link.split("#",2)[0].replace("&amp;","&");
        int sep=raw.indexOf("://");
        if(sep<1)throw new Subscription.Problem("Нет протокола","Missing scheme");
        String scheme=raw.substring(0,sep).toLowerCase(Locale.ROOT);
        if(!scheme.equals("vless")&&!scheme.equals("trojan"))throw new Subscription.Problem("Нужен VLESS или Trojan","Expected VLESS or Trojan");
        String[] parts=raw.substring(sep+3).split("[?]",2);
        String authority=parts[0];int at=authority.lastIndexOf('@');
        if(at<=0)throw new Subscription.Problem("Нет ID или пароля","Missing ID or password");
        String id=decode(authority.substring(0,at));
        String endpoint=authority.substring(at+1).split("/",2)[0];
        int colon=endpoint.lastIndexOf(':');
        if(colon<1)throw new Subscription.Problem("Нет порта сервера","Missing port");
        String host=endpoint.substring(0,colon).trim();
        if(host.startsWith("[")&&host.endsWith("]"))host=host.substring(1,host.length()-1);
        if(ChImport.local(host))
            throw new Subscription.Problem("Локальный или пустой адрес","Local or empty address");
        int port;
        try{port=Integer.parseInt(endpoint.substring(colon+1));if(port<1||port>65535)throw new NumberFormatException();}
        catch(NumberFormatException e){throw new Subscription.Problem("Порт вне диапазона 1–65535","Invalid port");}
        Map<String,String> u=new HashMap<>();
        if(parts.length==2)for(String item:parts[1].split("&")){
            String[] kv=item.split("=",2);if(kv.length==2)u.put(decode(kv[0]).toLowerCase(Locale.ROOT),decode(kv[1]));
        }
        String type=arg(u,"type",arg(u,"network","tcp")).trim().toLowerCase(Locale.ROOT);
        if(type.equals("websocket"))type="ws";
        if(type.equals("http-upgrade"))type="httpupgrade";
        if(type.equals("h2")||type.equals("http"))throw new Subscription.Problem("Устаревший транспорт HTTP/2","Legacy HTTP/2 transport");
        if(!Arrays.asList("tcp","raw","ws","grpc","xhttp","splithttp","httpupgrade").contains(type))
            throw new Subscription.Problem("Транспорт не поддержан","Unsupported transport");
        String pbk=arg(u,"pbk",arg(u,"publicKey",arg(u,"public_key","")));
        String security=arg(u,"security",!pbk.isEmpty()?"reality":scheme.equals("trojan")||"1".equals(u.get("tls"))||"true".equalsIgnoreCase(u.get("tls"))||"tls".equalsIgnoreCase(u.get("tls"))?"tls":"none").trim().toLowerCase(Locale.ROOT);
        if(!Arrays.asList("tls","reality","none").contains(security))
            throw new Subscription.Problem("Неизвестный режим security","Unknown security mode");
        if(security.equals("none")&&(!scheme.equals("vless")||!pbk.isEmpty()||!arg(u,"flow","").isEmpty()||u.containsKey("sni")||u.containsKey("servername")||u.containsKey("tls")))
            throw new Subscription.Problem("Противоречивые параметры TLS","Conflicting TLS options");
        JSONObject stream=obj("network",type,"security",security);
        JSONObject tls=obj("serverName",arg(u,"sni",arg(u,"serverName",host)),"fingerprint",arg(u,"fp","chrome"));
        if("reality".equals(security)){
            if(pbk.isEmpty())throw new Subscription.Problem("REALITY без pbk или publicKey","Missing REALITY public key");
            tls.put("publicKey",pbk).put("shortId",arg(u,"sid",arg(u,"shortId",""))).put("spiderX",arg(u,"spx","/"));
        }
        if("tls".equals(security)&&!arg(u,"alpn","").isEmpty())tls.put("alpn",new JSONArray(Arrays.asList(arg(u,"alpn","").split(","))));
        if("xhttp".equals(type)||"splithttp".equals(type))stream.put("network","xhttp").put("xhttpSettings",obj("path",arg(u,"path","/"),"host",arg(u,"host",host),"mode",arg(u,"mode","auto")));
        if("httpupgrade".equals(type))stream.put("httpupgradeSettings",obj("path",arg(u,"path","/"),"host",arg(u,"host",host)));
        if(!security.equals("none"))stream.put(security+"Settings",tls);
        if("ws".equals(type))stream.put("wsSettings",obj("path",arg(u,"path","/"),"host",arg(u,"host",host)));
        if("grpc".equals(type))stream.put("grpcSettings",obj("serviceName",arg(u,"serviceName",""),"authority",arg(u,"authority","")));
        JSONObject server=obj("address",host,"port",port),settings;
        if("vless".equals(scheme)){
            JSONObject user=obj("id",id,"flow",arg(u,"flow",""),"encryption",arg(u,"encryption","none"));
            settings=obj("vnext",new JSONArray().put(server.put("users",new JSONArray().put(user))));
        }else if("trojan".equals(scheme))settings=obj("servers",new JSONArray().put(server.put("password",id)));
        else throw new Exception();
        JSONObject inbound=obj("tag","tun-in","protocol","tun","settings",obj("name","refract","mtu",mtu),
           "sniffing",obj("enabled",sniff,"destOverride",new JSONArray().put("http").put("tls"),"routeOnly",true));
        JSONObject outbound=obj("tag","proxy","protocol",scheme,"settings",settings,"streamSettings",stream);
        return obj("log",obj("loglevel","none"),"inbounds",new JSONArray().put(inbound),"outbounds",new JSONArray().put(outbound)).toString();
    }
}
