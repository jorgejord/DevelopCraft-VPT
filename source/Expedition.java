import java.io.*;
import java.net.*;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.client.gui.screens.inventory.*;
import com.mojang.blaze3d.platform.InputConstants;

public final class Expedition {
    public interface Skill {
        void begin(Minecraft mc)throws Exception;
        String step(Minecraft mc, long time)throws Exception;
        void close(Minecraft mc);
    }
    public static boolean allowSale,allowNether;
    static boolean resourceTrip;
    static Skill current;
    static URLClassLoader loader;
    static long clock, hud, lost, tick, lastLoad, since, lastScan;
    static int count;
    static boolean armed, key, victory;
    static Object world;
    public static int keys;
    public static double pitch,yaw;
    public static Path base(){return WatchVPT.base;}
    public static void info(String s){WatchVPT.log("Mine "+s);}
    public static boolean active(){return current!=null;}
    public static int diamonds(Minecraft mc){
        int n=0;
        for(int i=0;i<36;i++){
            var stack=mc.player.getInventory().getItem(i);
            if(stack.is(Items.DIAMOND))n+=stack.getCount();
        }
        return n;
    }
    static void clear(Minecraft mc){
        var o=mc.options;
        WatchVPT.set(mc,0);
        o.keyShift.setDown(false);o.keySprint.setDown(false);
        o.keyUse.setDown(false);o.keyAttack.setDown(false);
        if(mc.gameMode!=null&&mc.player!=null)mc.gameMode.stopDestroyBlock();
    }
    static void stop(Minecraft mc,String why){
        if(current==null)return;
        var c=current;current=null;
        WatchVPT.epoch++;WatchVPT.running=false;
        try{clear(mc);c.close(mc);}catch(Throwable ex){WatchVPT.report(ex);}
        try{loader.close();}catch(Exception ex){}
        info("STOP "+why);
        if(mc.player!=null)WatchVPT.hud(mc,"Diamond   /   "+why);
    }
    static void begin(Minecraft mc,long now)throws Exception{
        if(!WatchVPT.target(mc)||mc.player==null||mc.level==null||!mc.player.isAlive()||(!Background.on&&!mc.isWindowActive())||
            !CommandCoach.smp(mc)||mc.gui.overlay()!=null||WatchVPT.running||CommandCoach.active){info("Not ready");return;}
        if(!WatchVPT.playable(mc)&&!(mc.gui.screen() instanceof InventoryScreen||mc.gui.screen() instanceof CraftingScreen||mc.gui.screen() instanceof FurnaceScreen)){
            info("Close other screens");return;
        }
        if(!armed){info("Travel with /rtp first");return;}
        if(loadedSpawn(mc)){info("Still at spawn");return;}
        if(mc.player.getHealth()<16||mc.player.isOnFire()||mc.player.isUnderWater()||mc.player.isInLava()){info("Not safe to start");return;}
        
        Path dir=base().resolve("skill");
        loader=new URLClassLoader(new URL[]{dir.toUri().toURL()},Expedition.class.getClassLoader());
        current=(Skill)loader.loadClass("DiamondMiner").getDeclaredConstructor().newInstance();
        clock=now;lost=0;hud=0;tick=0;world=mc.level;victory=false;keys=0;pitch=yaw=0;
        if(WatchVPT.child==null||!WatchVPT.child.isAlive()){
            WatchVPT.ready=false;WatchVPT.failed=false;
            Thread.ofPlatform().daemon().name("VPT-Inference").start(()->WatchVPT.inference(mc));
        }
        WatchVPT.epoch++;WatchVPT.running=true;WatchVPT.lastAction=now;
        current.begin(mc);
        info("Started, initial diamonds "+count);
    }
    static double oldX,oldZ;
    static long travel;
    static boolean loadedSpawn(Minecraft m){
        return Math.hypot(m.player.getX()-oldX,m.player.getZ()-oldZ)<40;
    }
    static void request(Minecraft m,long now)throws Exception{
        if(active()||WatchVPT.running||CommandCoach.active||!WatchVPT.playable(m)||!CommandCoach.smp(m)){info("Cannot start travel");return;}
        CommandCoach.init();
        if(!CommandCoach.book.map.get("rtp").sources.contains("owner"))return;
        oldX=m.player.getX();oldZ=m.player.getZ();count=diamonds(m);travel=now;armed=false;
        CommandCoach.level=m.level;CommandCoach.hp=m.player.getHealth();CommandCoach.active=true;CommandCoach.resume=false;
        CommandCoach.tried.clear();CommandCoach.wins=0;CommandCoach.arm=0;
        CommandCoach.send(m,"rtp",now,true);
        info("Requested resource world, diamonds="+count);
    }
    static void controls(Minecraft m,long now)throws Exception{
        if(lost>0){
            if(!Background.on||now-lost>60000||WatchVPT.take("stop")||WatchVPT.take("pausemine")||InputConstants.isKeyDown(InputConstants.KEY_F8)){
                lost=0;lastLoad=0;travel=0;resourceTrip=false;info("Travel stopped");return;
            }
            if(m.player!=null&&WatchVPT.target(m)){
                if(m.player.getHealth()<17||m.player.isOnFire()||m.player.isUnderWater()||m.player.isInLava()){
                    lost=0;lastLoad=0;info("Unsafe travel, disconnect");m.disconnectWithProgressScreen();return;
                }
                if(lastLoad==1&&now-lost>1700){
                    lastLoad=2;
                    if(!WatchVPT.playable(m)||!CommandCoach.smp(m)||m.player.getFoodData().getFoodLevel()<12){lost=0;info("Not ready to travel");return;}
                    request(m,now);
                }else if(lastLoad==2&&now-lost>2800&&m.gui.screen()!=null){
                    lastLoad=3;
                    try(var mod=new URLClassLoader(new URL[]{base().resolve("skill").toUri().toURL()},Expedition.class.getClassLoader())){
                        if(!Boolean.TRUE.equals(mod.loadClass("Resource").getMethod(resourceTrip?"select":"nether",Minecraft.class).invoke(null,m))){
                            lost=0;info("Unknown travel menu, stopped");return;
                        }
                    }
                    travel=now;
                }else if(lastLoad==3&&armed&&m.level!=null&&(resourceTrip?m.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD):m.level.dimension().equals(net.minecraft.world.level.Level.NETHER))&&m.player.onGround()&&WatchVPT.playable(m)&&CommandCoach.smp(m)){
                    lost=0;lastLoad=0;info(resourceTrip?"Resource confirmed":"Nether confirmed");resourceTrip=false;begin(m,now);return;
                }
            }
        }
        if(WatchVPT.take("trip"))request(m,now);
        if(travel>0&&now-travel<60000&&(!resourceTrip||lastLoad==3)&&m.player!=null&&CommandCoach.smp(m)&&!loadedSpawn(m)&&m.player.onGround()){
            armed=true;travel=0;info("Travel confirmed, y="+m.player.blockPosition().getY());
            if(!CommandCoach.active&&!CommandCoach.book.map.get("rtp").verified()){
                CommandCoach.book.learn("rtp","ok.teleport",now);CommandCoach.book.save();
            }
        }
        if(WatchVPT.take("mine")&&!active())begin(m,now);
        if(WatchVPT.take("pausemine"))stop(m,"Paused");
        if(WatchVPT.take("minestatus")){
            info("Status active="+active()+" armed="+armed+" ready="+WatchVPT.ready+" focus="+m.isWindowActive()+" screen="+(m.gui.screen()==null?"game":m.gui.screen().getClass().getSimpleName()));
            if(m.player!=null)info("HP="+m.player.getHealth()+" food="+m.player.getFoodData().getFoodLevel()+" Y="+m.player.blockPosition().getY()+" diamonds="+diamonds(m));
        }
    }
    static boolean run(Minecraft m,long now){
        try{
            if(now-lastScan>=150){lastScan=now;controls(m,now);}
            if(current==null)return lost>0&&!CommandCoach.active;
            boolean f8=InputConstants.isKeyDown(InputConstants.KEY_F8);
            WatchVPT.pressed=f8;
            if(f8||WatchVPT.take("stop")){stop(m,"Paused");return true;}
            if(m.player==null||m.level!=world||!WatchVPT.target(m)||!m.player.isAlive()){stop(m,"World changed");return true;}
            if(!Background.on&&!m.isWindowActive()){stop(m,"Focus lost");return true;}
            if(m.player.getHealth()<15||m.player.isOnFire()||m.player.isInLava()||m.player.isUnderWater()){
                stop(m,"Danger, disconnecting");
                m.disconnectWithProgressScreen();armed=false;return true;
            }
            if(diamonds(m)!=count){count=diamonds(m);info("Gem count "+count);}
            if(m.gui.overlay()!=null){stop(m,"Overlay");return true;}
            if(!WatchVPT.ready||now-WatchVPT.lastAction>1800){
                if(WatchVPT.failed||now-WatchVPT.lastAction>20000)stop(m,"Model offline");
                else{clear(m);WatchVPT.hud(m,"Diamond   /   VPT loading");}
                return true;
            }
            if(tick==m.level.getGameTime())return true;
            tick=m.level.getGameTime();
            String s=current.step(m,now);
            if(s!=null&&s.startsWith("STOP ")){
                boolean advance=allowNether&&s.equals("STOP Diamond set complete")&&Background.on&&!m.level.dimension().equals(net.minecraft.world.level.Level.NETHER)&&m.player.getHealth()>=19&&m.player.getFoodData().getFoodLevel()>=12&&m.gui.screen()==null;
                stop(m,s.substring(5));
                if(advance){resourceTrip=false;lost=now;lastLoad=1;info("Full set ready for Nether");}
                return true;
            }
            if(s!=null&&now-hud>300){WatchVPT.hud(m,"VPT  /  "+s+"  /  F8 stop");hud=now;}
            return true;
        }catch(Throwable ex){lost=0;WatchVPT.report(ex);stop(m,"Error");return true;}
    }
}


