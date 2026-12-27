import org.jf.dexlib2.*;import org.jf.dexlib2.writer.pool.*;
class ExtractSub{public static void main(String[] args)throws Exception{
var op=Opcodes.forApi(33); var pool=new DexPool(op);
for(String file:args)for(var c:DexFileFactory.loadDexFile(file,op).getClasses())if(c.getType().matches("L(kotlin/.*|kotlinx/(serialization|coroutines|atomicfu)/.*|okio/.*|okhttp3/.*|org/jetbrains/annotations/.*|slop/miho/chumpy/(db/(ProfileEntity|ProfileType)|sub/(SubscriptionParser|SubscriptionMetadata|SubscriptionHeaders|GeodataSources|SubscriptionLink|LinkUtils|LinkParsers|MiniYaml|ClashYamlParser|ClashRouting|NaiveProxyImport|ConfigParser|SingBoxOutbounds)).*)"))pool.internClass(c);
pool.writeTo(new org.jf.dexlib2.writer.io.FileDataStore(new java.io.File("Edge/classes3.dex")));}}
