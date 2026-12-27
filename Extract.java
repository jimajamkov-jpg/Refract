import org.jf.dexlib2.*;import org.jf.dexlib2.writer.pool.*;
class Extract{public static void main(String[] args)throws Exception{
var op=Opcodes.forApi(33); var pool=new DexPool(op);
for(var c:DexFileFactory.loadDexFile(args[0],op).getClasses())if(c.getType().matches("L(go|libv2ray)/.*"))pool.internClass(c);
pool.writeTo(new org.jf.dexlib2.writer.io.FileDataStore(new java.io.File(args[1])));}}
