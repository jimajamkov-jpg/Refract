package app.refract.vpn;
class PagerCheck{
 static int n;
 static void test(int size,int start,float travel,float speed,boolean cancel,int next,int interval,int duration){
    ServerPager p=new ServerPager();p.reset(start*3);p.begin();p.move(travel,size);p.release(speed,size,cancel);
    if(p.target!=next)throw new AssertionError(start+" -> "+p.target+" expected "+next);
    for(int i=0;i<200&&p.tick(interval,duration,true);i++){}
    if(p.position!=next||p.held||p.velocity!=0)throw new AssertionError("unsettled");
    n++;
 }
 public static void main(String[] args){
    if(ServerPager.pages(23)!=8||ServerPager.pages(3)!=1||ServerPager.horizontal(10,24)||!ServerPager.horizontal(21,9))throw new AssertionError();
    for(int ms:new int[]{8,16,33})for(int duration:new int[]{180,290,420}){
      for(int size:new int[]{1,3,4,6,23,49})for(int i=0;i<ServerPager.pages(size);i++){
          int right=Math.min(i+1,ServerPager.pages(size)-1),left=Math.max(i-1,0);
          test(size,i,.5f,0,false,right,ms,duration);
          test(size,i,-.6f,0,false,left,ms,duration);
          test(size,i,.14f,0,false,i,ms,duration);
          test(size,i,.12f,2,false,right,ms,duration);
          test(size,i,-.55f,-2,true,i,ms,duration);
      }
    }
    System.out.println(n+" gesture/settling tests passed");
 }
}
