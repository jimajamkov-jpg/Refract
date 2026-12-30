package app.refract.vpn;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
final class GeoIndex {
 static final class City {
  final String code,name; final double lat,lon;
  City(String cc,String town,float y,float x){code=cc;name=town;lat=Math.toRadians(y);lon=Math.toRadians(x);}
 }
 final ByteBuffer file; final int count,places,data,length;
 GeoIndex(ByteBuffer buffer){
  file=buffer.asReadOnlyBuffer();count=file.getInt(0);places=12+21*count;data=places+file.getInt(4);length=file.getInt(8);
  if(data+length!=file.capacity())throw new IllegalArgumentException("Geo index");
 }
 static int cmp(byte[] a,byte[] b){
  if(a.length!=b.length)return a.length-b.length;
  for(int j=0;j<a.length;j++){int d=(a[j]&255)-(b[j]&255);if(d!=0)return d;}return 0;
 }
 City find(byte[] target)throws IOException{
  ByteBuffer f=file.duplicate();int l=0,r=count;
  while(l<r){int m=(l+r)>>>1;f.position(12+m*21);byte[] start=new byte[f.get()];f.get(start);
   if(cmp(start,target)<=0)l=m+1;else r=m;
  }
  if(l==0)return null;
  int off=12+(l-1)*21;if(f.get(off)!=target.length)return null;
  int start=f.getInt(off+17),stop=l==count?length:f.getInt(off+38);
  byte[] packed=new byte[stop-start];f.position(data+start);f.get(packed);
  int id=0;byte[] ip=new byte[target.length];
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(new InflaterInputStream(new ByteArrayInputStream(packed))))){
   for(int skip;(skip=in.read())>=0;){
    in.readFully(ip,skip,ip.length-skip);if(cmp(ip,target)>0)break;
    id=(in.readUnsignedByte()<<16)|in.readUnsignedShort();
   }
  }
  if(id==0)return null;
  f.position(places+id);float lat=f.getFloat(),lon=f.getFloat();byte[] cc=new byte[2];f.get(cc);byte[] city=new byte[f.get()&255];f.get(city);
  return new City(new String(cc,StandardCharsets.US_ASCII),new String(city,StandardCharsets.UTF_8),lat,lon);
 }
}
