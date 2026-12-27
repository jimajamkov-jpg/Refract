package app.refract.vpn;
import org.json.*;
class ProfileCheck {
 static JSONObject stream(String l)throws Exception{
     String a=Subscription.parse(l).get(0);
     return new JSONObject(Profile.config(a,1500,false)).getJSONArray("outbounds").getJSONObject(0).getJSONObject("streamSettings");
 }
 public static void main(String[] args)throws Exception{
    String a="vless://test@example.org:443?";
    JSONObject v=stream(a+"type=XHTTP&security=Reality&publicKey=abc&shortId=dd&serverName=test.example");
    if(!v.getString("network").equals("xhttp")||!v.getJSONObject("realitySettings").getString("publicKey").equals("abc"))throw new AssertionError();
    if(!stream(a+"type=tcp&security=none").getString("security").equals("none"))throw new AssertionError();
    if(!stream(a+"pbk=abc").getString("security").equals("reality"))throw new AssertionError();
    if(!stream(a+"tls=1&network=websocket").has("wsSettings"))throw new AssertionError();
    if(!stream("TROJAN://test@[2001:db8::1]:443?type=grpc").has("tlsSettings"))throw new AssertionError();
    if(!stream(a+"security=tls&amp;type=HTTP-Upgrade").has("httpupgradeSettings"))throw new AssertionError();
    for(String key:new String[]{a+"security=reality",a+"security=none&pbk=abc",a+"security=unknown",a+"type=invalid",a.replace("443","0"),a.replace("example.org","127.0.0.1"),a+"sni=host",a+"security=none&flow=xtls-rprx-vision"}){
        try{stream(key);throw new AssertionError(key);}catch(Subscription.Problem ok){}
    }
    System.out.println("14 config checks passed");
 }
}
