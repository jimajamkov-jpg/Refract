package app.refract.vpn;
import java.io.*;import java.nio.channels.*;import java.net.*;import java.nio.*;
class GeoCheck{
 public static void main(String[]args)throws Exception{
 try(FileChannel ch=new FileInputStream(args.length>0?args[0]:"assets/city.geo").getChannel()){
 ByteBuffer raw=ch.map(FileChannel.MapMode.READ_ONLY,args.length>0?Long.parseLong(args[1]):0,new File("assets/city.geo").length());
 GeoIndex db=new GeoIndex(raw);
 String[] codes={"US","AU","RU","CA","-","-"};
 int i=0;
 for(String s:new String[]{"8.8.8.8","1.0.0.1","77.88.55.242","2001:4860:4860::8888","::1","127.0.0.1"}){
 GeoIndex.City v=db.find(InetAddress.getByName(s).getAddress());
 if(!codes[i++].equals(v==null?"-":v.code))throw new AssertionError(s);}
 for(i=0;i<db.count;i++){
 raw.position(12+21*i);byte[] ip=new byte[raw.get()];raw.get(ip);
 GeoIndex.City c=db.find(ip);
 if(c!=null&&(Math.abs(c.lat)>1.571||Math.abs(c.lon)>3.142))throw new AssertionError(i);
 }
 System.out.println("IPv4, IPv6, local addresses and "+i+" block starts OK");
 }}
}
