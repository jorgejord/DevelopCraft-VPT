import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;

/** Commands local to this installation. No network control or login automation. */
public final class ShareControl {
    private static long check, pulse;
    private static void restore(Minecraft m){
        if(Background.on){
            m.options.pauseOnLostFocus=Background.oldPause;
            Background.on=false;
        }
    }
    static void tick(Minecraft m,long now)throws Exception{
        if(now-check<140)return;
        check=now;
        Path home=WatchVPT.base;
        if(now-pulse>1100){
            pulse=now;
            String status=!WatchVPT.target(m)?"WAIT":Expedition.active()?"FARM":Expedition.lost!=0?"TRAVEL":
                WatchVPT.running?"VPT":CommandCoach.active?"LEARN":CommandCoach.smp(m)?"SMP":"LOBBY";
            try{Files.writeString(home.resolve("session.state"),status);}catch(java.io.IOException ignored){}
        }
        if(WatchVPT.take("halt")){
            WatchVPT.take("journey");WatchVPT.take("resume");WatchVPT.take("start");WatchVPT.take("study");
            if(CommandCoach.active)CommandCoach.cancel(m);
            Expedition.lost=0;Expedition.travel=0;Expedition.resourceTrip=false;Expedition.lastLoad=0;
            Expedition.stop(m,"Paused");WatchVPT.stop(m,"Paused");restore(m);WatchVPT.log("Controller paused");return;
        }
        if(Background.on&&!WatchVPT.running&&Expedition.lost==0&&!CommandCoach.active)restore(m);
        boolean travel=WatchVPT.take("journey");
        if(!travel&&!WatchVPT.take("resume"))return;
        if(!WatchVPT.target(m)||m.player==null||!CommandCoach.smp(m)||WatchVPT.running||CommandCoach.active||
           Expedition.lost!=0||m.gui.overlay()!=null||m.player.getHealth()<17||m.player.getFoodData().getFoodLevel()<12||
           !m.player.isAlive()||!m.player.onGround()||m.player.isOnFire()||m.player.isInWater()||m.player.isInLava()){
            WatchVPT.log("Controller rejected: enter SMP, stand safely, check health and hunger");return;
        }
        if(!travel&&(!Expedition.armed||Expedition.loadedSpawn(m)||Expedition.world!=m.level)){
            WatchVPT.log("Resume unavailable: start Resource mission first");return;
        }
        if(m.gui.screen()!=null&&!(m.gui.screen() instanceof PauseScreen&&!m.isWindowActive())){
            WatchVPT.log("Close chat, menus and inventory first");return;
        }
        Expedition.allowSale=Files.exists(home.resolve("allow-sale.flag"));
        Expedition.allowNether=Files.exists(home.resolve("allow-nether.flag"));
        Background.on=true;Background.oldPause=m.options.pauseOnLostFocus;m.options.pauseOnLostFocus=false;
        if(m.gui.screen() instanceof PauseScreen)m.gui.setScreen(null);
        if(travel){
            Expedition.armed=false;Expedition.travel=0;Expedition.resourceTrip=true;
            Expedition.lastLoad=1;Expedition.lost=now;WatchVPT.log("Resource mission starting");
        }else Expedition.begin(m,now);
    }
}
