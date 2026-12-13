import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.InteractionHand;
import java.lang.reflect.Field;
public class Background {
 static boolean on,oldPause,virtual;
 static Field mouse;
 static void virtual(Minecraft m,boolean active)throws Exception{
    if(virtual==active)return;
    if(mouse==null){mouse=m.mouseHandler.getClass().getDeclaredField("mouseGrabbed");mouse.setAccessible(true);}
    if(active&&m.mouseHandler.isMouseGrabbed())return;
    mouse.setBoolean(m.mouseHandler,active);virtual=active;
 }
 static void tick(Minecraft m)throws Exception{
    if(!on&&WatchVPT.take("background")&&WatchVPT.target(m)&&m.player!=null){
       on=true;oldPause=m.options.pauseOnLostFocus;m.options.pauseOnLostFocus=false;
       if(!m.isWindowActive()&&m.gui.screen() instanceof PauseScreen)m.gui.setScreen(null);
       WatchVPT.log("Background enabled");
    }
    if(on&&(WatchVPT.take("foreground")||!WatchVPT.target(m))){
       on=false;m.options.pauseOnLostFocus=oldPause;WatchVPT.log("Background disabled");
       Expedition.stop(m,"Paused");WatchVPT.stop(m,"Paused");
    }
    virtual(m,on&&!m.isWindowActive()&&Expedition.active()&&m.gui.screen()==null&&m.options.keyAttack.isDown());
    if(on&&WatchVPT.take("resource")&&CommandCoach.smp(m)&&!WatchVPT.running){
       try(var l=new java.net.URLClassLoader(new java.net.URL[]{WatchVPT.base.resolve("skill").toUri().toURL()},Background.class.getClassLoader())){
          if(Boolean.TRUE.equals(l.loadClass("Resource").getMethod("select",Minecraft.class).invoke(null,m)))Expedition.travel=System.currentTimeMillis();
       }catch(Throwable ex){WatchVPT.report(ex);}
    }
    if(on&&WatchVPT.take("refreshModel")&&!WatchVPT.running&&WatchVPT.child!=null&&WatchVPT.child.isAlive()){
       WatchVPT.child.getOutputStream().close(); WatchVPT.log("Refresh local VPT for preview");
    }
    if(on&&WatchVPT.take("leavegame")&&!WatchVPT.running&&m.player!=null&&m.gui.screen()==null){m.disconnectWithProgressScreen();return;}
    if(!on||m.player==null||m.level==null||m.getConnection()==null||!WatchVPT.take("lobby"))return;
    var p=m.player;var inv=p.getInventory();
    if(CommandCoach.smp(m))return;
    if(m.gui.screen() instanceof ContainerScreen c){
       for(var slot:c.getMenu().slots)if(slot.container==c.getMenu().getContainer()&&slot.hasItem()){
         var item=slot.getItem();
         String s=item.getHoverName().getString();WatchVPT.log("Selector "+slot.index+" "+item.getItem()+" "+s);
         if(item.is(Items.GRASS_BLOCK)&&(s.toLowerCase().contains("classic")||s.contains("ᴄʟᴀꜱꜱɪᴄ")||s.contains("ꜱᴍᴘ"))){
            m.gameMode.handleContainerInput(c.getMenu().containerId,slot.index,0,ContainerInput.PICKUP,p);return;
         }
       }
    }else if(m.gui.screen()==null&&!WatchVPT.running){
       for(int i=0;i<9;i++){
         var item=inv.getItem(i);
         if(item.isEmpty())continue;
         WatchVPT.log("Lobby "+i+" "+item.getItem()+" "+item.getHoverName().getString());
         if(i==2&&item.is(Items.CLOCK)){
           inv.setSelectedSlot(i);m.gameMode.useItem(p,InteractionHand.MAIN_HAND);return;
         }
       }
    }
 }
}
