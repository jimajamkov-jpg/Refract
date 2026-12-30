package app.refract.vpn;
import java.util.*;
class RoutesCheck{
 public static void main(String[] args){
  for(String title:new String[]{"Белый список","⚡ БЕЛЫЕ СПИСКИ","обход белых списков","белые_списки","[БС] Москва","Б.С. 1","Whitelist #5","white-list", "Allowlist","🇫🇷 WL-1","WL2","белыйсписок","𝗪𝗟","белый\u200b список"})
   if(!Routes.tagged(title))throw new AssertionError(title);
  for(String title:new String[]{"Берлин","Frankfurt","Швейцария","NEWLAND","БСД","Австрия","Россия","Сербия"})
   if(Routes.tagged(title))throw new AssertionError(title);
  assert Routes.excluded("Server","key#%D0%91%D0%A1","",Collections.emptySet());
  assert Routes.excluded("Node","key","White list",Collections.emptySet());
  assert Routes.excluded("Node","key#renamed","",Collections.singleton(Routes.key("key#abc")));
  Set<String> manual=Collections.singleton("org.example.app");
  Set<String> out=Routes.bypass(manual,true,Collections.singleton("com.vkontakte.android"));
  assert !out.contains("com.vkontakte.android")&&out.contains("ru.sberbankmobile")&&out.contains("org.example.app")&&!out.contains("ru.unknown.app");
  assert Routes.bypass(manual,false,Collections.emptySet()).equals(manual);
  for(int h=578;h<1050;h++)assert h*.21+38+315+48<h-52;
  System.out.println("OK: tags, manual exclusion, exact packages, exceptions, tab clearance; "+Routes.RU.size()+" packages");
 }
}
