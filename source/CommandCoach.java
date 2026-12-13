import java.util.*;
import java.nio.file.Path;
import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.client.multiplayer.chat.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import com.mojang.blaze3d.platform.InputConstants;

final class CommandCoach {
    static CommandBook book;
    static Field messages;
    static boolean active, resume, last7,last9,disabled, pausedForWarp;
    static long next, sent, arm, check, menuAt, lastSent, armAt, summaryTime;
    static int wins;
    static String cmd="", lastMode="";
    static Object level,armLevel;
    static float hp;
    static Screen opened;
    static final Set<String> tried=new HashSet<>();
    static final Set<GuiMessage> seen=Collections.newSetFromMap(new IdentityHashMap<>());
    static void init()throws Exception{
        if(book!=null)return;
        Path base=WatchVPT.base;
        messages=ChatComponent.class.getDeclaredField("allMessages");
        messages.setAccessible(true);
        book=new CommandBook(base.resolve("developcraft-memory.json"),base.resolve("DevelopCraft-commands.md"));
        book.save();
    }
    static void say(Minecraft m,String s){
        if(m.player!=null)m.gui.hud.setOverlayMessage(Component.literal("VPT  |  "+s),false);
    }
    static boolean smp(Minecraft m){
        if(!WatchVPT.target(m)||m.player==null||m.level==null||m.getConnection()==null)return false;
        var o=m.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        if(o==null)return false;
        String name=java.text.Normalizer.normalize(o.getDisplayName().getString(),java.text.Normalizer.Form.NFKC)
            .replaceAll("§.","").replace("ᴅ","D").replace("ᴇ","E").replace("ᴠ","V").replace("ʟ","L")
            .replace("ᴏ","O").replace("ᴘ","P").replace("ꜱ","S").replace("ᴍ","M").toUpperCase(Locale.ROOT).replaceAll("[^A-Z+]","");
        if(!name.equals(lastMode)){lastMode=name;WatchVPT.log("Mode "+name.substring(0,Math.min(32,name.length())));}
        var root=m.getConnection().getCommands().getRoot();
        return name.contains("DEVELOP")&&name.contains("SMP") ||
            root.getChild("guide")!=null&&root.getChild("menu")!=null&&root.getChild("warplist")!=null&&root.getChild("rtp")!=null;
    }
    static void observe(Minecraft m){
        var root=m.getConnection().getCommands().getRoot();
        book.advertise(root.getChildren().stream().map(n->n.getName()).toList());
    }
    @SuppressWarnings("unchecked")
    static List<GuiMessage> chat(Minecraft m)throws Exception{
        return (List<GuiMessage>)messages.get(m.gui.hud.getChat());
    }
    static void begin(Minecraft m,boolean play)throws Exception{
        arm=0;
        if(disabled||!WatchVPT.playable(m)||!smp(m)){
            if(play)WatchVPT.start(m);
            else {say(m,"F7 needs DevelopCraft SMP");WatchVPT.log("Study unavailable: focus SMP and close menus");}
            return;
        }
        init();observe(m);
        for(GuiMessage msg:chat(m))if(msg.source()==GuiMessageSource.SYSTEM_SERVER){
            String text=msg.content().getString().strip();
            if(text.startsWith("✦ TIPS")||text.startsWith("✦  TIPS"))book.discover(text,"tip");
        }
        book.save();
        if(WatchVPT.running) WatchVPT.stop(m,"Study");
        tried.clear();wins=0;level=m.level;hp=m.player.getHealth();
        active=true;resume=play;cmd="";opened=null;
        next=Math.max(System.currentTimeMillis()+500,lastSent+6500);
        WatchVPT.log("Command study "+(play?"play":"explore")+" roots="+book.advertised.size());
        say(m,"Learning commands   /   F7 stop");
    }
    static void cancel(Minecraft m){
        arm=0;active=false;resume=false;cmd="";opened=null;seen.clear();
        say(m,"Command study paused");WatchVPT.log("Command study paused");
    }
    static void send(Minecraft m,String name,long now,boolean confirmed)throws Exception{
        if(!WatchVPT.playable(m)||!smp(m)||m.level!=level||now-lastSent<6000||
           !(confirmed?name.equals("rtp"):CommandBook.READ.contains(name))){cancel(m);return;}
        cmd=name;sent=now;lastSent=now;tried.add(cmd);opened=null;pausedForWarp=false;
        seen.clear();seen.addAll(chat(m));
        m.getConnection().sendCommand(cmd);
        WatchVPT.log("Learn /"+cmd+" sent");
        say(m,"/"+cmd+"   /   waiting");
    }
    static void result(Minecraft m,String outcome,long now)throws Exception{
        book.learn(cmd,outcome,now);book.save();
        if(outcome.startsWith("ok."))wins++;
        WatchVPT.log("Learn /"+cmd+" "+outcome+" verified="+wins+" of "+tried.size());
        say(m,"/"+cmd+"   /   "+CommandBook.summary(book.map.get(cmd)));
        boolean end=cmd.equals("rtp")||outcome.equals("bad.cooldown");
        cmd="";seen.clear();opened=null;
        next=Math.max(sent+6500,now+1800);
        if(end){active=false;resume=false;}
    }
    static void keys(Minecraft m,long now)throws Exception{
        boolean k7=InputConstants.isKeyDown(InputConstants.KEY_F7),k9=InputConstants.isKeyDown(InputConstants.KEY_F9);
        boolean a=k7&&!last7,b=k9&&!last9;last7=k7;last9=k9;
        if(arm>0&&(arm<now||armLevel!=m.level||!WatchVPT.playable(m)))arm=0;
        if(!m.isWindowActive()||!WatchVPT.target(m))return;
        if(a){if(active)cancel(m);else begin(m,false);return;}
        if(b&&WatchVPT.playable(m)&&smp(m)){
            if(active){cancel(m);return;}
            if(WatchVPT.running)WatchVPT.stop(m,"Paused");
            if(now-lastSent<6500){say(m,"Please wait");return;}
            if(arm==0){
                arm=now+4000;armAt=now;armLevel=m.level;
                say(m,"F9 อีกครั้งใน 4 วินาที เพื่อ /rtp ไปโลกหาของ");
                return;
            }
            if(now-armAt<250)return;
            arm=0;init();level=m.level;hp=m.player.getHealth();active=true;resume=false;tried.clear();wins=0;
            send(m,"rtp",now,true);
        }
    }
    static void tick(Minecraft m,long now){
        if(disabled)return;
        try {
            keys(m,now);
            if(!active||now<check)return;
            check=now+100;
            if(!Background.on&&!m.isWindowActive()||m.level!=level||m.player==null||!m.player.isAlive()||!smp(m)||m.player.getHealth()<hp||
               m.player.isInLava()||m.player.isUnderWater()||m.gui.overlay()!=null){cancel(m);return;}
            if(m.gui.screen()!=null){
                if(cmd.equals("menu")&&m.gui.screen() instanceof DialogScreen<?> screen){
                    if(opened!=null&&opened!=screen){cancel(m);return;}
                    if(opened==null){opened=screen;menuAt=now;}
                    if(now-menuAt<2100)return;
                    var field=DialogScreen.class.getDeclaredField("dialog");
                    field.setAccessible(true);
                    if(!(field.get(screen) instanceof MultiActionDialog dialog)){cancel(m);return;}
                    // Learn labels, never evaluate a server-provided button action.
                    var labels=dialog.actions().stream().map(a->a.button().label().getString()).toList();
                    if(labels.stream().noneMatch(t->t.contains("/rtp"))||labels.stream().noneMatch(t->t.contains("/spawn"))){
                        cancel(m);return;
                    }
                    for(var label:labels)book.discover(label,"menu");
                    WatchVPT.log("Learn /menu dialog buttons="+labels.size()+" links="+book.map.values().stream().filter(s->s.sources.contains("menu")).count());
                    if(screen.shouldCloseOnEsc())screen.runAction(Optional.empty(),DialogAction.CLOSE);
                    result(m,"ok.menu",now);
                    if(m.gui.screen()!=null)cancel(m);
                    return;
                }
                if(cmd.isEmpty()||cmd.equals("rtp")||!(m.gui.screen() instanceof ContainerScreen menu)||
                   (opened!=null&&opened!=menu)||!menu.getMenu().getCarried().isEmpty()){cancel(m);return;}
                if(opened==null){opened=menu;menuAt=now;}
                if(now-menuAt<2000)return;
                int items=0;
                for(var slot:menu.getMenu().slots)if(slot.container==menu.getMenu().getContainer()&&slot.hasItem()){
                    var stack=slot.getItem();
                    book.discover(stack.getHoverName().getString(),cmd);
                    var lore=stack.get(DataComponents.LORE);
                    if(lore!=null) for(var line:lore.lines())book.discover(line.getString(),cmd);
                    items++;
                }
                if(items==0&&now-menuAt<4000)return;
                WatchVPT.log("Learn /"+cmd+" menu items="+items+" links="+book.map.values().stream().filter(s->s.sources.contains(cmd)).count());
                if(!Set.of("guide","menu","help","warplist").contains(cmd)||items==0){result(m,"unclear",now);cancel(m);return;}
                if(m.gui.screen()==opened)menu.onClose();
                result(m,"ok.menu",now);return;
            }
            if(opened!=null||!Background.on&&!m.mouseHandler.isMouseGrabbed()){cancel(m);return;}
            if(cmd.isEmpty()){
                if(now<next)return;
                observe(m);
                String choice=book.choose(!resume,tried,now);
                if(choice==null||tried.size()>=(resume?1:4)){
                    boolean play=resume;active=false;resume=false;book.save();
                    say(m,"Study complete   /   "+wins+" verified   /   F8 play");
                    WatchVPT.log("Study complete verified="+wins+" tried="+tried.size());
                    if(play)WatchVPT.start(m);
                    return;
                }
                send(m,choice,now,false);return;
            }
            for(GuiMessage msg:chat(m)){
                if(!seen.add(msg)||msg.source()!=GuiMessageSource.SYSTEM_SERVER)continue;
                String line=msg.content().getString().strip().replaceAll("§.","");
                if(line.contains("»")&&!(line.startsWith("[XConomy]")||line.contains("รายการจุดวาร์ป")||line.startsWith("[✔]")||line.startsWith("[➤]")||line.startsWith("ยอดเงิน")||line.startsWith("เงินของคุณ")||line.startsWith("Ping")))continue;
                String answer=CommandBook.reply(cmd,line);
                if(answer==null)continue;
                if(answer.equals("waiting")){pausedForWarp=true;say(m,"/rtp   /   ยืนรอการวาร์ป");continue;}
                if(answer.equals("ok.warps"))book.warpNames(line);
                if(answer.equals("ok.help"))book.discover(line,cmd);
                result(m,answer,now);return;
            }
            if(now-sent>(cmd.equals("rtp")?30000:5500))result(m,"unclear",now);
        }catch(Throwable t){WatchVPT.report(t);cancel(m);disabled=true;}
    }
}
