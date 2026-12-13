import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.server.dialog.*;
import net.minecraft.network.chat.ClickEvent;
public class Resource {
 static java.util.List<Object> children(net.minecraft.client.gui.components.events.ContainerEventHandler screen){
    var xs=new java.util.ArrayList<Object>();for(var c:screen.children()){xs.add(c);if(c instanceof net.minecraft.client.gui.components.events.ContainerEventHandler v)xs.addAll(children(v));}return xs;
 }
 public static boolean select(Minecraft m)throws Exception{return open(m,false);}
 public static boolean nether(Minecraft m)throws Exception{return open(m,true);}
 static boolean open(Minecraft m,boolean nether)throws Exception{
   if(!(m.gui.screen() instanceof DialogScreen<?> screen))return false;
   var field=DialogScreen.class.getDeclaredField("dialog");
   field.setAccessible(true);
   if(!(field.get(screen) instanceof MultiActionDialog dialog))return false;
   Expedition.info("Dialog "+dialog.common().title().getString());
   for(var a:dialog.actions()){
      String tip=a.button().tooltip().map(t->t.getString()).orElse("");
      if(dialog.common().title().getString().contains("RTP MENU")&&(nether?(tip.contains("NETHER")&&tip.contains("โลกนรก")&&tip.contains("ไว้หาของ")):(tip.contains("RESOURCE")&&tip.contains("โลกหาของ ฟาร์มของ")))&&!tip.contains("เงิน")&&!tip.contains("$")&&a.action().map(t->t.getClass().getSimpleName()).orElse("").equals("CustomAll")){
         for(var x:children(screen))if(x instanceof net.minecraft.client.gui.components.AbstractButton b&&b.active&&b.getMessage().getString().equals(a.button().label().getString())){
            b.onPress(new net.minecraft.client.input.KeyEvent(257,0,0));Expedition.info(nether?"RTP selected Nether":"RTP selected Resource");return true;
         }
      }
   }
   return false;
 }
}
