package app.refract.vpn;
import org.json.*;

final class TileProfile {
    static final String[] DNS={"1.1.1.1","9.9.9.9","8.8.8.8"};
    final String link,name,group;
    TileProfile(String link,String name){this(link,name,"");}
    TileProfile(String link,String name,String group){this.link=link;this.name=name;this.group=group;}
    static TileProfile read(String raw)throws Exception{
        if(raw==null||raw.isEmpty())return null;
        JSONObject data=new JSONObject(raw);
        JSONArray keys=data.getJSONArray("keys"),names=data.getJSONArray("names");
        int index=data.optInt("node",0);
        if(index<0||index>=keys.length()||index>=names.length())return null;
        return new TileProfile(keys.getString(index),names.getString(index));
    }
    static boolean needsConfirmation(String config)throws Exception{
        return !"tls".equals(security(config))&&!"reality".equals(security(config));
    }
    private static String security(String config)throws Exception{
        return new JSONObject(config).getJSONArray("outbounds").getJSONObject(0).getJSONObject("streamSettings").getString("security");
    }
}
