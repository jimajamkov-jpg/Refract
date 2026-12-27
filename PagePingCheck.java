package app.refract.vpn;
class PagePingCheck{
 public static void main(String[]args){
    if(ServerPager.pingHit(0,0)||!ServerPager.needsProbe(false,true,1)||ServerPager.needsProbe(true,true,1)||ServerPager.needsProbe(false,false,1)||!ServerPager.needsProbe(false,false,60000))throw new AssertionError();
    for(int size=1;size<=3000;size++){
        float y=ServerPager.pingTop(size);
        if((size>3&&y<=309)||y<=Math.min(size,3)*88-12||!ServerPager.pingHit(y+24,size)||ServerPager.pingHit(y-1,size)||ServerPager.pingHit(y+49,size))throw new AssertionError();
        for(int page=0;page<ServerPager.pages(size);page++){
            int first=page*3,last=ServerPager.stop(first,size);
            if(last>size||last<=first||last-first>3||last<size&&last-first!=3)throw new AssertionError();
        }
    }
    for(int h=578;h<=1200;h++)if(h*.21+38+ServerPager.pingTop(23)+48+3>=h-48)throw new AssertionError();
    System.out.println("Page ping bounds, taps, layout, cache override OK");
 }
}
