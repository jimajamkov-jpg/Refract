package app.refract.vpn;
import java.util.*;
class NoticeCheck{
 public static void main(String[] args)throws Exception{
    ChImport c=new ChImport();
    String s="vless://dummy@127.0.0.1:443?security=tls#Notice%201\nvless://dummy@0.0.0.0:0#Notice+2\ntrojan://x@localhost:443#Notice%203";
    int count=0;
    for(String l:c.parse(Base64.getEncoder().encodeToString(s.getBytes("UTF-8")),Collections.emptyMap())){
        try{Profile.config(l,1500,false);count++;}catch(Subscription.Problem e){c.noticeFrom(l);}
    }
    if(count!=0||!c.notes.equals(Arrays.asList("Notice 1","Notice 2","Notice 3")))throw new AssertionError(c.notes);
    if(ChImport.safe("https://example.org/token").contains("example"))throw new AssertionError();
    System.out.println("Three notices, no endpoints. Redaction OK");
 }
}
