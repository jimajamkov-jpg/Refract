package app.refract.vpn;
import java.net.*;
import java.util.*;
class QuickCheck {
    public static void main(String[] args)throws Exception{
        for(int h=578;h<=1200;h++){
            float y=QuickTools.top(h);
            float b=QuickTools.buttonHeight(h),g=QuickTools.GAP;
            if(y<h*.22f+65||y+2*b+g>h-257||QuickTools.hit(56,y+b/2,h)!=34||QuickTools.hit(56,y+b*1.5f+g,h)!=35||QuickTools.hit(144,y+35,h)!=-1||g-2*2.86f<10)throw new AssertionError(h);
            for(int k=1;k<g;k++)if(QuickTools.hit(56,y+b+k,h)!=-1)throw new AssertionError(h);
        }
        List<String> test=Arrays.asList("a#1","b#2","c#3");
        if(QuickTools.selected(test,"c#3")!=2||QuickTools.selected(test,"b#4")!=1||QuickTools.selected(test,"x")!=0)throw new AssertionError();
        for(String scheme:new String[]{"vless","trojan"}){
            String config=Profile.config(scheme+"://abc@example.org:4443?security=tls",1500,false);
            InetSocketAddress endpoint=QuickTools.endpoint(config);
            if(!endpoint.getHostString().equals("example.org")||endpoint.getPort()!=4443)throw new AssertionError();
        }
        try(ServerSocket sock=new ServerSocket(0,8,InetAddress.getLoopbackAddress())){
            int delay=QuickTools.measure(new InetSocketAddress(sock.getInetAddress(),sock.getLocalPort()));
            sock.setSoTimeout(1000);
            for(int i=0;i<3;i++)sock.accept().close();
            if(delay<=0)throw new AssertionError();
        }
        System.out.println("623 heights, selection, VLESS/Trojan and 3 TCP handshakes OK");
    }
}
