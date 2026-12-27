package libv2ray; public class CoreController{public native void startLoop(String config,int fd)throws Exception;public native boolean getIsRunning();public native void stopLoop()throws Exception;}
