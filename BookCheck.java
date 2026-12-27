package app.refract.vpn;
import java.net.URI;import java.util.*;
class BookCheck{
 static ArrayList<String> list(String... s){return new ArrayList<>(Arrays.asList(s));}
 public static void main(String[] args)throws Exception{
    Book b=new Book();
    ChImport m=new ChImport();
    URI a=new URI("https://example.org/a"),c=a.resolve("/b");
    b.active=b.update(a,1,list("a","b"),list("A","B"),m);b.active.node=1;
    b=Book.read(b.active.json().toString(),1);
    b.active.title="First";b.active=b.update(c,2,list("c"),list("C"),m);
    b=Book.read(b.pack(),1);
    if(!TileProfile.read(b.pack()).link.equals("c")||b.entries.size()!=2||b.find(a).node!=1||b.active.profile!=2)throw new AssertionError();
    b.update(a,1,list("b","a"),list("B","A"),m);
    if(b.find(a).node!=0||!b.find(a).title.equals("First"))throw new AssertionError();
    try{b.update(c,1,list(),list(),m);throw new AssertionError();}catch(IllegalArgumentException ok){}
    if(!b.active.keys.equals(list("c")))throw new AssertionError();
    b.active=b.find(a);b=Book.read(b.pack(),1);
    if(b.entries.get(0)!=b.active||b.entries.get(1).profile!=2)throw new AssertionError();
    System.out.println("Migration, same-host URLs, profiles, selection, failed update, tile OK");
 }
}
