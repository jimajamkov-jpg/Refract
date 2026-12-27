package app.refract.vpn;
import android.security.keystore.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.*;
import android.content.SharedPreferences;
import java.util.Base64;

final class Vault{
    private static SecretKey key()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        String alias="RefractSubscriptions";
        if(ks.containsAlias(alias))return (SecretKey)ks.getKey(alias,null);
        KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    static void put(SharedPreferences p,String text)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
        byte[] bytes=c.doFinal(text.getBytes("UTF-8"));
        p.edit().putString("vault",Base64.getEncoder().encodeToString(c.getIV())+"."+Base64.getEncoder().encodeToString(bytes)).apply();
    }
    static String get(SharedPreferences p)throws Exception{
        String raw=p.getString("vault","");if(raw.isEmpty())return "";
        String[] parts=raw.split("[.]");Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.getDecoder().decode(parts[0])));
        return new String(c.doFinal(Base64.getDecoder().decode(parts[1])),"UTF-8");
    }
}
