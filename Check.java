package app.refract.vpn;
import java.util.*;import java.net.*;
public class Check {
    public static void main(String[] args)throws Exception{
        String k="vless://test@example.org:443?security=reality&type=xhttp&pbk=abc#Тест";
        String t="trojan://fake@example.net:443?security=tls&type=httpupgrade";
        String raw="\ufeff"+k+"\r\n"+t+"\n"+k;
        for(String in:new String[]{raw,Base64.getEncoder().encodeToString(raw.getBytes("UTF-8")),Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes("UTF-8")),new org.json.JSONArray().put(k).put(t).toString()})
            if(!Subscription.parse(in).equals(Arrays.asList(k,t)))throw new AssertionError();
        String j="{ 'remarks':'Test', 'outbounds':[{'protocol':'vless','settings':{'vnext':[{'address':'test.example','port':443,'users':[{'id':'abc'}]}]},'streamSettings':{'security':'reality','realitySettings':{'publicKey':'key'},'network':'xhttp','xhttpSettings':{'path':'/test'}}}]}".replace((char)39,(char)34);
        for(String in:new String[]{j,"["+j+"]"}){
            String key=Subscription.parse(in).get(0);
            if(!key.contains("pbk=key")||!key.contains("type=xhttp")||!key.contains("path=%2Ftest"))throw new AssertionError(key);
        }
        URI u=new URI("https://example.org/a");
        if(!Subscription.redirect(u,"/b").toString().equals("https://example.org/b"))throw new AssertionError();
        for(String loc:new String[]{"http://example.org/a","https://example.com/a","//elsewhere.example/test"})try{Subscription.redirect(u,loc);throw new AssertionError();}catch(Subscription.Problem good){}
        for(String bad:new String[]{"<html>login</html>","","{}","vmess://xxx","{oops"})try{Subscription.parse(bad);throw new AssertionError();}catch(Subscription.Problem good){}
        System.out.println("15 checks passed");
    }
}
