import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.Locale;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

public class WatchVPT {
    static final String SERVER="Mc-DevelopCraft.net";
    static Path base;
    static volatile Process child;
    static volatile boolean ready, busy, running, failed;
    static volatile long epoch, lastAction;
    static long nextGuard;
    static boolean guarded;
    static final ArrayBlockingQueue<Frame> queue = new ArrayBlockingQueue<>(1);
    record Frame(long seq, long time, int width, int height, byte[] pixels){}
    static long started, nextCapture, lastCheck, lastHud;
    static boolean pressed, held;
    static int count;
    static double px,py,pz,travel;
    static float health;
    static Object level;
    static String keys="";
    static void log(String s){
        try { Files.writeString(base.resolve("client.log"),java.time.LocalTime.now()+" "+s+"\n",StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
        catch(Exception e){}
    }
    static void report(Throwable t) {
        StringWriter sw=new StringWriter();
        t.printStackTrace(new PrintWriter(sw));log(sw.toString());
    }
    public static void premain(String args) throws Exception {
        base=Path.of(WatchVPT.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent();
        for(String id:new String[]{"journey","resume","foreground","background","start","study","mine","trip","resource","pausemine","stop","lobby","portal","join","record","film"})Files.deleteIfExists(base.resolve(id+".once"));
        log("Minecraft VPT 26.3 client started");
        Thread.ofPlatform().daemon().name("VPT-Client").start(()->{
            try {
                Thread.sleep(9500);
                Minecraft mc;
                while((mc=Minecraft.getInstance())==null || !mc.isGameLoadFinished()) Thread.sleep(300);
                final Minecraft game=mc;
                log("Game ready");
                while(game.isRunning()){
                    game.submit(()->tick(game)).join();
                    Thread.sleep(running?15:12);
                }
            } catch(Throwable t){ report(t); }
            finally { if(child!=null)child.destroy(); }
        });
    }
    static boolean target(Minecraft m) {
        ServerData s=m.getCurrentServer();
        return s!=null && (SERVER.equalsIgnoreCase(s.ip)||(SERVER+":25565").equalsIgnoreCase(s.ip));
    }
    static boolean take(String name){
        try {Path p=base.resolve(name+".once");if(!Files.isRegularFile(p))return false;
            boolean fresh=Math.abs(System.currentTimeMillis()-Files.getLastModifiedTime(p).toMillis())<12000;
            return Files.deleteIfExists(p)&&fresh;}
        catch(Exception e){return false;}
    }
    static void command(Minecraft m) throws Exception {
        if(m.player==null&&m.getConnection()==null&&(m.gui.screen() instanceof ProgressScreen||m.gui.screen() instanceof DisconnectedScreen) && take("backtitle"))m.gui.setScreen(new TitleScreen());if(m.gui.screen() instanceof TitleScreen && take("join")){
            ServerList servers=new ServerList(m); servers.load();
            ServerData data=null;
            for(int i=0;i<servers.size();i++) if(SERVER.equalsIgnoreCase(servers.get(i).ip))data=servers.get(i);
            if(data==null)data=new ServerData("DevelopCraft",SERVER,ServerData.Type.OTHER);
            log("Connecting to "+SERVER);
            ConnectScreen.startConnecting(m.gui.screen(),m,ServerAddress.parseString(SERVER),data,false,null);
        }
        if(take("stop")){if(CommandCoach.active)CommandCoach.cancel(m);stop(m,"stopped");}
        if(m.player==null || !target(m) || m.getConnection()==null) return;
        if(take("check")&&CommandCoach.smp(m)){
            String reason=terrain(m,0);
            WatchVPT.log("Stationary guard test: "+(reason==null?"clear":reason));
        }
        if(take("study")&&!CommandCoach.active)CommandCoach.begin(m,false);
        if(take("start")&&!running&&!CommandCoach.active)CommandCoach.begin(m,true);
    }
    static boolean playable(Minecraft m){
        return m.player!=null && m.level!=null && m.player.isAlive() && m.gui.screen()==null &&
        m.gui.overlay()==null && (Background.on||m.isWindowActive() && m.mouseHandler.isMouseGrabbed()) && target(m);
    }
    static void hud(Minecraft m,String msg){m.gui.hud.setOverlayMessage(Component.literal(msg),false);}
    static void start(Minecraft m){
        if(!playable(m)){log("Start skipped: focus game and close menus");return;}
        guarded=m.isLocalServer()||CommandCoach.smp(m)||!m.player.getInventory().isEmpty();
        nextGuard=0;
        if(guarded){
            var why=terrain(m,0);
            if(why!=null){log("Start blocked: "+why);hud(m,"VPT  /  "+why);return;}
        }
        if(child==null||!child.isAlive()){
            ready=false;failed=false;
            Thread.ofPlatform().daemon().name("VPT-Inference").start(()->inference(m));
        }
        epoch++;travel=0;count=0;keys="";lastHud=0;
        level=m.level;px=m.player.getX();py=m.player.getY();pz=m.player.getZ();health=m.player.getHealth();
        running=true;started=System.currentTimeMillis();lastAction=started;
        log("Start VPT");hud(m,"VPT   /   Loading   /   F8 stop");
    }
    static void stop(Minecraft m,String why){
        if(!running)return;
        epoch++; running=false;release(m);
        log(String.format(Locale.ROOT,"STOP %s  frames %d  travelled %.1f",why,count,travel));
        if(m.player!=null)hud(m,"VPT   /   "+why+"   /   F8 start");
    }
    static void set(Minecraft m,int bits){
        var o=m.options;
        o.keyUp.setDown((bits&1)!=0); o.keyDown.setDown((bits&2)!=0);
        o.keyLeft.setDown((bits&4)!=0);o.keyRight.setDown((bits&8)!=0);
        o.keyJump.setDown((bits&16)!=0);
        held=bits!=0;
    }
    static void release(Minecraft m){ if(held)set(m,0); }
    static String terrain(Minecraft m,int bits){
        var p=m.player;
        var v=p.getDeltaMovement();
        if(!p.isAlive()||p.getHealth()<12||p.isOnFire()||p.isInLava()||p.isUnderWater())return "Unsafe";
        if(v.horizontalDistance()>0.62)return "Fast movement";
        double x=p.getX(),z=p.getZ(),radius=TerrainGuard.margin(v.horizontalDistance());
        int baseY=(int)Math.floor(p.getY());
        BlockPos.MutableBlockPos probe=new BlockPos.MutableBlockPos();
        for(int bx=(int)Math.floor(x-radius);bx<=(int)Math.floor(x+radius);bx++){
            for(int bz=(int)Math.floor(z-radius);bz<=(int)Math.floor(z+radius);bz++){
                if(!TerrainGuard.near(x,z,bx,bz,radius))continue;
                for(int by=baseY-3;by<=baseY+2;by++){
                    var b=m.level.getBlockState(probe.set(bx,by,bz)).getBlock();
                    if(b==Blocks.CAMPFIRE||b==Blocks.SOUL_CAMPFIRE||b==Blocks.FIRE||b==Blocks.SOUL_FIRE||
                       b==Blocks.MAGMA_BLOCK||b==Blocks.LAVA||b==Blocks.WITHER_ROSE||b==Blocks.CACTUS||
                       b==Blocks.SWEET_BERRY_BUSH||b==Blocks.POWDER_SNOW||b==Blocks.POINTED_DRIPSTONE)
                        return "Hazard nearby";
                }
            }
        }
        if((bits&15)==0||!p.onGround())return null;
        double angle=Math.toRadians(p.getYRot()),f=(bits&1)-((bits>>1)&1),l=((bits>>2)&1)-((bits>>3)&1);
        double dx=l*Math.cos(angle)-f*Math.sin(angle),dz=f*Math.cos(angle)+l*Math.sin(angle);
        double length=Math.max(1,Math.hypot(dx,dz));
        for(double d=0.5;d<=2.5;d+=0.5){
            int bx=(int)Math.floor(x+dx*d/length),bz=(int)Math.floor(z+dz*d/length);
            boolean a=m.level.getBlockState(probe.set(bx,baseY-1,bz)).isSolid();
            boolean b=m.level.getBlockState(probe.set(bx,baseY-2,bz)).isSolid();
            boolean c=m.level.getBlockState(probe.set(bx,baseY-3,bz)).isSolid();
            if(TerrainGuard.tooDeep(true,a,b,c))return "Drop ahead";
        }
        return null;
    }
    static void capture(Minecraft m,long now){
            if(ready&&!busy&&now>=nextCapture){
                busy=true;nextCapture=now+49;
                long seq=epoch;
                Screenshot.takeScreenshot(m.gameRenderer.mainRenderTarget(),img->{
                    try(img){
                        if(!running||seq!=epoch){busy=false;return;}
                        int w=img.getWidth(),h=img.getHeight();
                        int tw=Math.min(854,w),th=Math.max(1,h*tw/w);
                        byte[] pix=new byte[tw*th*3];
                        int j=0;
                        for(int y=0;y<th;y++)for(int x=0;x<tw;x++){
                            int c=img.getPixel(x*w/tw,y*h/th);
                            pix[j++]=(byte)(c>>16);pix[j++]=(byte)(c>>8);pix[j++]=(byte)c;
                        }
                        if(!queue.offer(new Frame(seq,now,tw,th,pix)))busy=false;
                    }catch(Throwable t){busy=false;failed=true;report(t);}
                });
            }
    }
    static void tick(Minecraft m){
        long now=System.currentTimeMillis();
        try{
            ShareControl.tick(m,now);Background.tick(m);if(Expedition.run(m,now)){if(Expedition.active())capture(m,now);return;}
            if(now-lastCheck>180){lastCheck=now;command(m);}
            CommandCoach.tick(m,now);
            boolean key=InputConstants.isKeyDown(InputConstants.KEY_F8);
            if(key&&!pressed&&m.isWindowActive()&&target(m)){
                if(CommandCoach.active)CommandCoach.cancel(m);else if(running)stop(m,"Paused");else CommandCoach.begin(m,true);
            }
            pressed=key;
            if(!running)return;
            if(!playable(m)||m.level!=level){stop(m,"Paused");return;}
            if(!guarded&&(!m.player.getInventory().isEmpty()||CommandCoach.smp(m)))guarded=true;
            if(guarded&&now>=nextGuard){
                nextGuard=now+45;
                String why=terrain(m,0);
                if(why!=null){stop(m,why);return;}
            }
            if(failed||now-lastAction>(count==0?30000:4000)){stop(m,"Model offline");return;}
            if(now-started>180000){stop(m,"Demo complete");return;}
            if(now-lastAction>220)release(m);
            var p=m.player;
            double step=Math.hypot(p.getX()-px,p.getZ()-pz);
            if(p.getHealth()<health || p.getY()<py-2.7 || step>4 || p.isInLava() || p.isUnderWater()){
                stop(m,"Safety pause");return;
            }
            travel+=step;px=p.getX();pz=p.getZ();health=p.getHealth();
            if(p.onGround())py=p.getY();
            if(now-lastHud>300){
                hud(m, "VPT  1x   /   "+(ready?keys:"Loading")+"   /   F8 stop");lastHud=now;
            }
            capture(m,now);
        }catch(Throwable t){report(t);stop(m,"Error");throw new RuntimeException(t);}
    }
    static void inference(Minecraft m){
        try{
            child=new ProcessBuilder(base.resolve("env/Scripts/python.exe").toString(),"-u","play.py")
                .directory(base.toFile()).redirectError(base.resolve("model.log").toFile()).start();
            try(var out=new DataOutputStream(new BufferedOutputStream(child.getOutputStream()));
                var in=new BufferedReader(new InputStreamReader(child.getInputStream(),StandardCharsets.US_ASCII))){
                if(!"READY".equals(in.readLine()))throw new IOException("VPT failed to load");
                ready=true;log("Model ready");
                while(child.isAlive()){
                    Frame f=queue.poll(1,TimeUnit.SECONDS);
                    if(f==null)continue;
                    out.writeInt((int)f.seq);out.writeInt(f.width);out.writeInt(f.height);out.write(f.pixels);out.flush();
                    String[] a=in.readLine().split(" ");
                    int bits=Integer.parseInt(a[0])&31;
                    double pitch=Double.parseDouble(a[1]),yaw=Double.parseDouble(a[2]);
                    if(!Double.isFinite(pitch+yaw)||Math.abs(pitch)>11||Math.abs(yaw)>11)throw new IOException("Invalid angles");
                    m.execute(()->{
                        busy=false;
                        long t=System.currentTimeMillis();
                        if(Expedition.active()&&running&&epoch==f.seq){
                            Expedition.keys=bits;Expedition.yaw=yaw;Expedition.pitch=pitch;lastAction=t;return;
                        }
                        if(!running||epoch!=f.seq||!playable(m)||m.level!=level||t-f.time>500)return;
                        double delta=Math.clamp(pitch,-50-m.player.getXRot(),50-m.player.getXRot());
                        m.player.turn(yaw/0.15,delta/0.15);
                        if(guarded&&bits!=0){
                            String why=terrain(m,bits);
                            if(why!=null){stop(m,why);return;}
                        }
                        set(m,bits);
                        lastAction=t;count++;
                        keys=((bits&1)>0?"W ":"")+((bits&2)>0?"S ":"")+((bits&4)>0?"A ":"")+((bits&8)>0?"D ":"")+((bits&16)>0?"Jump ":"");
                        if(keys.isEmpty())keys=yaw!=0||pitch!=0?"Look":"Idle";
                        if(count%50==1)log(String.format(Locale.ROOT,"frames %d, distance %.1f, %s",count,travel,keys));
                    });
                }
            }
        }catch(Throwable e){report(e);}
        finally {ready=false;busy=false;failed=true;if(child!=null)child.destroy();}
    }
}



