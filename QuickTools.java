package app.refract.vpn;
import java.net.*;
import java.util.*;
import org.json.*;

final class QuickTools {
    static final float GAP=16;
    static float buttonHeight(float h){return Math.max(48,Math.min(106,(h*.78f-352-GAP)/2));}
    static float top(float h){return (h*.22f+54+h-244)/2-buttonHeight(h)-GAP/2;}
    static int hit(float x,float y,float height){
        float dy=y-top(height),b=buttonHeight(height);
        if(x<18||x>94)return -1;
        if(dy>=0&&dy<=b)return 34;
        return dy>=b+GAP&&dy<=2*b+GAP?35:-1;
    }
    static int selected(List<String> fresh,String previous){
        int exact=fresh.indexOf(previous);
        if(exact>=0)return exact;
        if(previous!=null){
            String key=previous.split("#",2)[0];
            for(int i=0;i<fresh.size();i++)if(fresh.get(i).split("#",2)[0].equals(key))return i;
        }
        return 0;
    }
    static InetSocketAddress endpoint(String config)throws Exception{
        JSONObject s=new JSONObject(config).getJSONArray("outbounds").getJSONObject(0).getJSONObject("settings");
        JSONObject entry=s.getJSONArray(s.has("vnext")?"vnext":"servers").getJSONObject(0);
        return InetSocketAddress.createUnresolved(entry.getString("address"),entry.getInt("port"));
    }
    static int measure(InetSocketAddress target)throws Exception{
        return measure(target,false);
    }
    static int measure(InetSocketAddress target,boolean automatic)throws Exception{
        InetAddress[] addresses=InetAddress.getAllByName(target.getHostString());
        long deadline=System.nanoTime()+4500000000L;
        int[] values=new int[3];int count=0;
        for(InetAddress addr:addresses){
            if(automatic&&(addr.isLoopbackAddress()||addr.isSiteLocalAddress()||addr.isLinkLocalAddress()||addr.isAnyLocalAddress()||addr.isMulticastAddress()||(addr instanceof Inet6Address&&(addr.getAddress()[0]&254)==252)))continue;
            for(int i=0;i<3;i++){
                long remaining=(deadline-System.nanoTime())/1000000;
                if(remaining<=0)break;
                try(Socket socket=new Socket()){
                    InetSocketAddress peer=new InetSocketAddress(addr,target.getPort());
                    long start=System.nanoTime();
                    socket.connect(peer,(int)Math.min(remaining,1500));
                    values[count++]=(int)Math.max(1,(System.nanoTime()-start+500000)/1000000);
                }catch(java.io.IOException e){break;}
            }
            if(count>0)break;
        }
        if(count==0)throw new SocketTimeoutException();
        Arrays.sort(values,0,count);
        return (values[count/2]+values[(count-1)/2])/2;
    }
}
