package app.refract.vpn;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.*;
import org.json.*;

final class Subscription {
    static final class Problem extends IOException {
        final String ru,eng;
        Problem(String r,String e){super(e);ru=r;eng=e;}
    }
    static String read(InputStream data)throws IOException {
        try(InputStream f=data; ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;
            while((n=f.read(buf))!=-1){
                if(out.size()+n>4194304)throw new Problem("Ответ больше 4 МБ","Response exceeds 4 MB");
                out.write(buf,0,n);
            }
            return out.toString("UTF-8");
        }
    }
    static URI redirect(URI u,String loc)throws Exception{
        if(loc==null)throw new Problem("Нет адреса перенаправления","Missing redirect URL");
        URI v=u.resolve(loc);
        if(!"https".equalsIgnoreCase(v.getScheme())||v.getUserInfo()!=null||!u.getHost().equalsIgnoreCase(v.getHost())||u.getPort()!=v.getPort())
            throw new Problem("Перенаправление на другой адрес заблокировано","Cross-origin redirect blocked");
        return v;
    }
    static String get(URI u,String agent,int seconds,boolean follow,Map<String,String> request,Map<String,List<String>> response)throws Exception{
        for(int i=0;i<5;i++){
            HttpsURLConnection c=(HttpsURLConnection)u.toURL().openConnection();
            try{
                c.setConnectTimeout(seconds*1000);c.setReadTimeout(seconds*1000);c.setInstanceFollowRedirects(false);
                for(Map.Entry<String,String> e:request.entrySet())c.setRequestProperty(e.getKey(),e.getValue());
                c.setUseCaches(false);c.setRequestProperty("User-Agent",agent);c.setRequestProperty("Accept-Encoding","gzip");
                int code=c.getResponseCode();
                if(code==301||code==302||code==303||code==307||code==308){
                    if(!follow)throw new Problem("HTTP "+code+" · Перенаправления отключены","HTTP "+code+" · Redirects off");
                    u=redirect(u,c.getHeaderField("Location"));continue;
                }
                for(Map.Entry<String,List<String>> header:c.getHeaderFields().entrySet())if(header.getKey()!=null)response.put(header.getKey(),header.getValue());
                if(code<200||code>=300){
                    String prefix="HTTP "+code+" · ";
                    if(code==401||code==403)throw new Problem(prefix+"Сервер отказал в доступе",prefix+"Access denied");
                    if(code==404||code==410)throw new Problem(prefix+"Ссылка недоступна",prefix+"Link unavailable");
                    if(code==429)throw new Problem(prefix+"Повтори позже",prefix+"Try later");
                    throw new Problem(prefix+"Ошибка сервера",prefix+"Server error");
                }
                try(InputStream f=c.getInputStream()){
                    return read("gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(f):f);
                }
            }finally{c.disconnect();}
        }
        throw new Problem("Слишком много перенаправлений","Too many redirects");
    }
    static String enc(String x)throws Exception{return URLEncoder.encode(x,"UTF-8").replace("+","%20");}
    static void param(StringBuilder q,String key,String value)throws Exception{
        if(!value.isEmpty())q.append("&").append(key).append("=").append(enc(value));
    }
    static String jsonLink(JSONObject ob,String name)throws Exception{
        String proto=ob.getString("protocol");
        if(!proto.equals("vless")&&!proto.equals("trojan"))return null;
        boolean vl=proto.equals("vless");
        JSONObject settings=ob.getJSONObject("settings");
        JSONArray servers=settings.optJSONArray(vl?"vnext":"servers");
        JSONObject srv=servers==null?settings:servers.getJSONObject(0);
        JSONObject user=vl&&srv.has("users")?srv.getJSONArray("users").getJSONObject(0):srv;
        String host=srv.getString("address");
        if(!host.matches("[A-Za-z0-9._:-]+"))return null;
        if(host.contains(":"))host="["+host+"]";
        JSONObject stream=ob.getJSONObject("streamSettings");
        String type=stream.optString("network","tcp"),security=stream.optString("security",vl?"none":"tls");
        JSONObject tls=stream.optJSONObject(security+"Settings");
        if(tls==null)tls=new JSONObject();
        StringBuilder q=new StringBuilder(proto+"://"+enc(user.getString(vl?"id":"password"))+"@"+host+":"+srv.getInt("port")+"?security="+enc(security));
        param(q,"type",type);param(q,"sni",tls.optString("serverName"));param(q,"fp",tls.optString("fingerprint"));
        param(q,"pbk",tls.optString("publicKey",tls.optString("password")));param(q,"sid",tls.optString("shortId"));
        param(q,"spx",tls.optString("spiderX"));param(q,"flow",user.optString("flow"));param(q,"encryption",user.optString("encryption"));
        if(tls.optJSONArray("alpn")!=null){
            JSONArray a=tls.getJSONArray("alpn");StringJoiner j=new StringJoiner(",");
            for(int i=0;i<a.length();i++)j.add(a.getString(i));param(q,"alpn",j.toString());
        }
        JSONObject tr=stream.optJSONObject(type+"Settings");
        if(tr!=null){
            for(String key:new String[]{"path","serviceName","mode","authority"})param(q,key,tr.optString(key));
            JSONObject headers=tr.optJSONObject("headers");
            param(q,"host",tr.optString("host",headers==null?"":headers.optString("Host")));
        }
        return q+"#"+enc(name);
    }
    static ArrayList<String> parse(String input)throws Exception{
        String raw=input.replace("\uFEFF","").trim();
        if(raw.isEmpty())throw new Problem("Сервер вернул пустой ответ","Empty response");
        if(!raw.contains("://")&&!raw.startsWith("{")&&!raw.startsWith("[")&&!raw.startsWith("<")){
            try{raw=new String(Base64.getDecoder().decode(raw.replaceAll("\\s","").replace('-','+').replace('_','/')),"UTF-8").replace("\uFEFF","").trim();}
            catch(IllegalArgumentException ignored){}
        }
        if(raw.startsWith("<"))throw new Problem("Вместо подписки пришла веб-страница","Received a web page");
        LinkedHashSet<String> links=new LinkedHashSet<>();
        if(raw.startsWith("{")||raw.startsWith("[")){
            JSONArray entries;
            try{entries=raw.startsWith("[")?new JSONArray(raw):new JSONArray().put(new JSONObject(raw));}
            catch(JSONException e){throw new Problem("Повреждён JSON","Malformed JSON");}
            for(int i=0;i<entries.length()&&links.size()<3000;i++){
                Object entry=entries.opt(i);
                if(entry instanceof String){links.add((String)entry);continue;}
                if(!(entry instanceof JSONObject))continue;
                JSONObject root=(JSONObject)entry;
                JSONArray obs=root.optJSONArray("outbounds");if(obs==null)obs=new JSONArray().put(root);
                for(int k=0;k<obs.length()&&links.size()<3000;k++)try{
                    JSONObject ob=obs.getJSONObject(k);
                    String link=jsonLink(ob,root.optString("remarks",ob.optString("tag","Server")));
                    if(link!=null)links.add(link);
                }catch(Exception ignored){}
            }
            if(links.isEmpty())throw new Problem("JSON без узлов VLESS или Trojan","No VLESS or Trojan in JSON");
        }else{
            for(String l:raw.split("[\\r\\n]+")){
                String s=l.trim();
                if((s.regionMatches(true,0,"vless://",0,8)||s.regionMatches(true,0,"trojan://",0,9))&&s.length()<32768)links.add(s);
                if(links.size()>=3000)break;
            }
        }
        if(links.isEmpty())throw new Problem("Не найдено VLESS или Trojan","No VLESS or Trojan links");
        return new ArrayList<>(links);
    }
}
