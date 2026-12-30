package app.refract.vpn;
import java.util.*;
import java.util.regex.Pattern;
import java.text.Normalizer;
final class Routes {
    static final Set<String> RU=Collections.unmodifiableSet(new HashSet<>(Arrays.asList((
        "ru.sberbankmobile com.idamob.tinkoff.android ru.vtb24.mobilebanking.android ru.alfabank.mobile.android ru.raiffeisennews ru.gazprombank.android.mobilebank.app ru.sovcomcard.halva.v1 "+
        "ru.rutube.app ru.vk.store com.vkontakte.android ru.ok.android com.vk.im ru.oneme.app ru.mail.mailapp ru.mail.cloud ru.mail.calendar "+
        "ru.yandex.searchplugin ru.yandex.yandexmaps ru.yandex.yandexnavi ru.yandex.taxi ru.yandex.eda ru.yandex.market ru.yandex.music ru.yandex.disk ru.yandex.mail ru.yandex.weatherplugin ru.kinopoisk ru.yandex.drive ru.yandex.station "+
        "ru.dublgis.dgismobile ru.ozon.app.android com.wildberries.ru com.avito.android ru.lenta.lentochka ru.pyaterochka.app ru.tander.magnit com.vkusvill ru.beru.android ru.sbermarket.android ru.samokat.app "+
        "ru.mts.mymts ru.megafon.mlk ru.tele2.mytele2 ru.beeline.services ru.yota.android ru.rzd.pass ru.mos.polls ru.mos.pgu ru.mos.transport ru.pochta.russianpost.client.android ru.mos.metro ru.domclick.mortgage ru.gosuslugi.goskey ru.minsvyaz.gosuslugi ru.gosuslugi.pos ru.mos.dnevnik")
        .split(" "))));
    static final Pattern SPECIAL=Pattern.compile("(?:^|[^\\p{L}\\p{N}])(?:бел[а-я]*\\s*списк[а-я]*|бел[а-я]*\\s*список|бс|б\\s+с|wl|w\\s+l|white\\s*list(?:ed|s)?|allow\\s*list(?:ed|s)?|whitelist|white|обход\\s+(?:глушилок|блокировок\\s+оператора)|анти\\s*глушилк[а-я]*)(?=$|[^\\p{L}])");
    static boolean tagged(String title){
        if(title==null)return false;
        String s=Normalizer.normalize(title,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("[\\p{Cf}\\p{M}]","").replaceAll("[^\\p{L}\\p{N}]+"," ");
        return SPECIAL.matcher(s).find();
    }
    static boolean excluded(String name,String link,String title,Set<String> blocked){
        if(tagged(title)||tagged(name)||blocked.contains(key(link)))return true;
        int n=link.indexOf('#');if(n<0)return false;
        String fragment=link.substring(n+1);
        try{fragment=java.net.URLDecoder.decode(fragment,"UTF-8");}catch(Exception ignored){}
        return tagged(fragment);
    }
    static String key(String link){
        try{return Base64.getEncoder().encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(link.split("#",2)[0].getBytes("UTF-8")));}catch(Exception e){throw new AssertionError();}
    }
    static Set<String> bypass(Set<String> manual,boolean ru,Set<String> exceptions){
        Set<String> out=new HashSet<>();
        if(ru){out.addAll(RU);out.removeAll(exceptions);}
        out.addAll(manual);return out;
    }
}
