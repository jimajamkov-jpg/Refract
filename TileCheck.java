package app.refract.vpn;
import org.json.*;
class TileCheck{
    public static void main(String[] args)throws Exception{
        String a="vless://test@example.org:443?security=tls";
        String b="vless://test@example.org:443?security=reality&pbk=test";
        JSONObject v=new JSONObject().put("keys",new JSONArray().put(a).put(b)).put("names",new JSONArray().put("A").put("B")).put("node",1);
        TileProfile t=TileProfile.read(v.toString());
        if(!t.link.equals(b)||!t.name.equals("B"))throw new AssertionError();
        if(TileProfile.read("")!=null||TileProfile.read(v.put("node",2).toString())!=null)throw new AssertionError();
        if(TileProfile.needsConfirmation(Profile.config(a,1500,false))||TileProfile.needsConfirmation(Profile.config(b,1500,false)))throw new AssertionError();
        if(!TileProfile.needsConfirmation(Profile.config("vless://test@example.org:443?security=none",1500,false)))throw new AssertionError();
        System.out.println("Saved server, blank and stale profiles, TLS/REALITY/none checks passed");
    }
}
