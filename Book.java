package app.refract.vpn;
import java.util.*;
import java.net.URI;
import org.json.*;

final class Book {
    static final class Entry {
        URI url;
        String title="",usage="",expiry="";
        int node,profile,subscribed;
        ArrayList<String> keys=new ArrayList<>(),names=new ArrayList<>();
        String label(){return title.isEmpty()?(url==null?"Local":url.getHost()):title;}
        JSONObject json()throws Exception{
            return new JSONObject().put("url",url==null?"":url.toString()).put("title",title).put("usage",usage).put("expiry",expiry)
              .put("node",node).put("profile",profile).put("subscribed",subscribed).put("keys",new JSONArray(keys)).put("names",new JSONArray(names));
        }
    }
    ArrayList<Entry> entries=new ArrayList<>();
    Entry active;
    Entry find(URI url){for(Entry e:entries)if(Objects.equals(e.url,url))return e;return null;}
    Entry update(URI url,int profile,ArrayList<String> keys,ArrayList<String> names,ChImport meta){
        if(keys.isEmpty()||keys.size()!=names.size())throw new IllegalArgumentException();
        Entry e=find(url);
        if(e==null){e=new Entry();e.url=url;entries.add(e);e.title=meta.title;}
        String last=e.keys.isEmpty()?null:e.keys.get(e.node);
        int n=keys.size();
        if(url==null){
            for(int i=0;i<n;i++)if(!e.keys.contains(keys.get(i))){e.keys.add(keys.get(i));e.names.add(names.get(i));}
            e.node=e.keys.indexOf(keys.get(0));
        }else{
            for(int i=e.subscribed;i<e.keys.size();i++)if(!keys.contains(e.keys.get(i))){keys.add(e.keys.get(i));names.add(e.names.get(i));}
            e.keys=keys;e.names=names;e.subscribed=n;e.node=QuickTools.selected(keys,last);
        }
        e.profile=profile;e.usage=meta.usage;e.expiry=meta.expiry;return e;
    }
    String pack()throws Exception{
        if(active==null)return "";
        JSONArray others=new JSONArray();
        for(Entry e:entries)if(e!=active)others.put(e.json());
        return active.json().put("index",entries.indexOf(active)).put("others",others).toString();
    }
    static Book read(String raw,int fallback)throws Exception{
        Book b=new Book();JSONObject root=new JSONObject(raw);JSONArray other=root.optJSONArray("others");
        int count=other==null?0:other.length(),chosen=Math.max(0,Math.min(count,root.optInt("index",0)));
        for(int i=0;i<=count;i++){
            JSONObject o=i==chosen?root:other.getJSONObject(i<chosen?i:i-1);
            Entry e=new Entry();String u=o.optString("url","");
            if(!u.isEmpty())e.url=new URI(u);
            JSONArray k=o.getJSONArray("keys"),n=o.getJSONArray("names");
            for(int j=0;j<k.length();j++){e.keys.add(k.getString(j));e.names.add(n.getString(j));}
            e.title=o.optString("title","");e.expiry=o.optString("expiry","");e.usage=o.optString("usage","");
            e.node=Math.max(0,Math.min(k.length()-1,o.optInt("node",0)));e.profile=o.optInt("profile",fallback);
            e.subscribed=o.optInt("subscribed",k.length());b.entries.add(e);if(i==chosen)b.active=e;
        }
        return b;
    }
}
