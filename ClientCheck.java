package app.refract.vpn;
import java.net.URI;
import java.util.*;
public class ClientCheck{
 public static void main(String[] args)throws Exception{
    for(int p=0;p<3;p++)for(boolean ex:new boolean[]{false,true}){
        String agent=ClientProfile.agent(p,ex);
        if(!agent.startsWith(new String[]{"Refract/","Happ/","INCY/"}[p])||agent.contains("Android")!=ex)throw new AssertionError();
    }
    for(boolean id:new boolean[]{false,true})for(boolean meta:new boolean[]{false,true}){
        Map<String,String> h=ClientProfile.headers(id,meta,"example","17","Test","ru");
        if(h.size()!=(id?2:0)+(meta?4:0)||h.containsKey("x-hwid")!=id||h.containsKey("x-device-model")!=meta)throw new AssertionError();
    }
    String key=ClientProfile.scope(new URI("https://TEST.example/secret"));
    if(!key.equals(ClientProfile.scope(new URI("https://test.example:443/a"))))throw new AssertionError();
    if(key.equals(ClientProfile.scope(new URI("https://test.example:444/a")))||key.contains("secret"))throw new AssertionError();
    if(key.equals(ClientProfile.scope(new URI("https://other.example/a"))))throw new AssertionError();
    System.out.println("Client profile checks passed");
 }
}
