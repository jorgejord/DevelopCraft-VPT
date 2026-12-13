import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import com.google.gson.*;
import com.google.gson.reflect.TypeToken;

/** Online estimates per server and mode. No chat lines or item lore are saved. */
final class CommandBook {
    static final List<String> READ=List.of("guide","menu","warplist","balance","bal","ping","help");
    static final Set<String> OBSERVE=Set.of("rtp spawn warp playerwarp pssetting pv leaderboard dailyquest reward skill setting cosmetic home sethome back shop ah order quests quest afk rules crates tpa jobs sell trade pay rewards daily kits team market auction list vote rank discord web skills claim land wild ps clan tpaccept repair workbench craft enderchest ec fly fish fishing trash playtime stats baltop money points cosmetics tags lobby hub server god feed heal delhome homes".split(" "));
    static final List<String> NAMES=List.of("guide","menu","warplist","balance","bal","ping","help","rtp","spawn","warp","rules");
    static final String[] TASKS={"ดูคู่มือและคำสั่งเบื้องต้น","เปิดเมนูหลัก","ดูรายชื่อจุดวาร์ป","ดูยอดเงิน","ดูยอดเงิน","ดูเวลาแฝง","ดูวิธีใช้คำสั่ง","วาร์ปไปโลกหาของ","กลับจุดเกิด","เลือกจุดวาร์ป","ดูข้อกำหนด"};
    static final Pattern TOKEN=Pattern.compile("(?<![a-zA-Z0-9_:/])/(\\w{1,24})(?![a-zA-Z0-9_:-])");
    static final Pattern WARP=Pattern.compile("\\[([a-z0-9_]{2,24})\\]");
    static final Gson JSON=new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    static class Skill {
        int ok,bad,unclear;
        long last;
        String outcome="";
        TreeSet<String> sources=new TreeSet<>(), destinations=new TreeSet<>();
        double mean(){return (1.0+ok)/(2.0+ok+bad+0.5*unclear);}
        boolean verified(){return ok>0 && outcome.startsWith("ok.");}
    }
    final Path file,report;
    final TreeMap<String,Skill> map=new TreeMap<>();
    final Set<String> advertised=new HashSet<>();
    boolean dirty;
    CommandBook(Path file,Path report)throws IOException{
        this.file=file;this.report=report;
        if(Files.exists(file)){
            Map<String,Skill> old=JSON.fromJson(Files.readString(file),new TypeToken<TreeMap<String,Skill>>(){}.getType());
            for(var e:old.entrySet()) if(known(e.getKey())&&e.getValue()!=null)map.put(e.getKey(),e.getValue());
        }
        note("rtp","owner");note("playerwarp","tip");note("guide","tip");note("menu","sidebar");note("warplist","history");note("spawn","history");
        note("warp","incomplete");note("rules","incomplete");
    }
    static boolean known(String cmd){return READ.contains(cmd)||OBSERVE.contains(cmd);}
    void note(String cmd,String source){
        if(known(cmd)&&map.computeIfAbsent(cmd,k->new Skill()).sources.add(source))dirty=true;
    }
    void discover(String text,String source){
        Matcher m=TOKEN.matcher(text.toLowerCase(Locale.ROOT));
        while(m.find())note(m.group(1),source);
    }
    void advertise(Collection<String> commands){
        advertised.clear();
        for(String cmd:commands)if(known(cmd)){advertised.add(cmd);note(cmd,"tree");}
    }
    // Explore new read-only commands. On a play run prefer a useful verified command.
    String choose(boolean explore,Set<String> tried,long now){
        String best=null;double top=-1e6;
        for(String cmd:READ){
            Skill s=map.get(cmd);
            if(s==null||tried.contains(cmd)||s.last>0&&now-s.last<90000)continue;
            if(!advertised.contains(cmd)&&Collections.disjoint(s.sources,List.of("tip","sidebar","history","guide","menu","help")))continue;
            if(s.bad>0&&!s.verified()&&now-s.last<86400000L)continue;
            if(s.unclear>0&&!s.verified()&&now-s.last<1800000L)continue;
            if((cmd.equals("bal")||cmd.equals("balance"))&&tried.stream().anyMatch(c->(c.equals("bal")||c.equals("balance"))&&map.get(c).verified()))continue;
            if(!explore&&!s.verified()&&s.last>0)continue; if(!explore&&cmd.equals("menu"))continue;
            double score=s.mean()*4;
            if(explore){
                if(s.last==0)score+=12; if(cmd.equals("ping"))score+=0.8;
                if(s.sources.contains("guide")||s.sources.contains("tip"))score+=1.2;
                if(cmd.equals("guide"))score+=3;
                if(cmd.equals("menu")||cmd.equals("warplist"))score+=2;
                if(s.verified()&&now-s.last<1800000L)continue;
                score-=READ.indexOf(cmd)*0.12;
            }else{
                if(s.verified())score+=10;
                if(cmd.equals("warplist"))score+=2;
                if(cmd.equals("guide"))score+=1;
                if(s.last>0&&now-s.last<900000L)continue;
            }
            if(score>top){best=cmd;top=score;}
        }
        return best;
    }
    static String reply(String cmd,String raw){
        String s=raw.toLowerCase(Locale.ROOT).strip();
        if(s.contains("unknown or incomplete command")||s.startsWith("unknown command")||s.contains("ไม่พบคำสั่ง")||s.contains("ไม่มีสิทธิ์")||s.contains("no permission")||s.contains("do not have permission"))return "bad.rejected";
        if(cmd.equals("rtp")&&(s.contains("ยกเลิกการวาร์ป")||s.contains("teleport cancelled")))return "bad.cancelled";
        if(s.contains("cooldown")||s.contains("กรุณารออีก")||s.contains("too fast"))return "bad.cooldown";
        return switch(cmd){
            case "warplist" -> (s.contains("รายการจุดวาร์ป")||s.startsWith("warps:")||s.contains("available warps"))?"ok.warps":null;
            case "guide","help" -> !s.contains("tips")&&(s.contains("คำสั่ง")||s.contains("commands")||s.contains("help page")||s.contains("คู่มือ"))&&s.contains("/")?"ok.help":null;
            case "balance","bal" -> s.matches("(?s).*(your balance|^balance|ยอดเงิน|เงินของคุณ|เงินคงเหลือ|คุณมีเงิน|เงินในบัญชี|เงินที่มี|ยอดคงเหลือ|balance:|^เงิน:|^\\[xconomy\\]).*\\d.*")&&!s.contains("administrator")?"ok.balance":null;
            case "ping" -> s.matches("(?s).*(ping|ค่าปิง|ความหน่วง).*\\d+\\s*(ms|มิลลิวินาที).*")?"ok.ping":null;
            case "rtp" -> s.contains("วาร์ปเรียบร้อย")||s.contains("successfully teleported")?"ok.teleport":s.contains("กำลังค้นหาตำแหน่งสุ่ม")||s.contains("กำลังจะวาร์ป")||s.contains("ยืนอยู่นิ่ง")||s.contains("teleporting")?"waiting":null;
            default -> null;
        };
    }
    void warpNames(String text){
        if(!"ok.warps".equals(reply("warplist",text)))return;
        Matcher m=WARP.matcher(text);
        Skill s=map.get("warplist");
        while(m.find()&&s.destinations.size()<30)if(s.destinations.add(m.group(1)))dirty=true;
    }
    void learn(String cmd,String outcome,long now){
        if(!READ.contains(cmd)&&!cmd.equals("rtp"))throw new IllegalArgumentException();
        note(cmd,"attempt");Skill s=map.get(cmd);
        s.last=now;s.outcome=outcome;
        if(outcome.startsWith("ok."))s.ok++;
        else if(outcome.startsWith("bad."))s.bad++;
        else s.unclear++;
        dirty=true;
    }
    static String summary(Skill s){
        return switch(s.outcome){
            case "ok.menu" -> "เปิดเมนูได้";
            case "ok.warps" -> "ได้รับรายชื่อจุดวาร์ป";
            case "ok.help" -> "ได้รับคู่มือ";
            case "ok.balance" -> "ได้รับยอดเงิน";
            case "ok.ping" -> "ได้รับค่าเวลาแฝง";
            case "ok.teleport" -> "วาร์ปสำเร็จ";
            case "bad.rejected" -> "เซิร์ฟเวอร์ไม่รับคำสั่ง";
            case "bad.cancelled" -> "การวาร์ปถูกยกเลิก";
            case "bad.cooldown" -> "ต้องรอก่อนใช้ซ้ำ";
            case "unclear" -> "ยังยืนยันผลไม่ได้";
            default -> s.sources.contains("owner")?"ผู้เล่นสอน ยังไม่ได้วาร์ป":s.sources.contains("incomplete")?"เคยได้รับข้อผิดพลาด ยังไม่ลองซ้ำ":"ยังไม่ทดลอง";
        };
    }
    static void write(Path dest,String body)throws IOException{
        Path tmp=dest.resolveSibling(dest.getFileName()+".tmp");
        Files.writeString(tmp,body);
        try{Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(AtomicMoveNotSupportedException e){Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING);}
    }
    void save()throws IOException{
        if(!dirty&&Files.exists(file)&&Files.exists(report))return;
        write(file,JSON.toJson(map)+"\n");
        StringBuilder b=new StringBuilder("# คำสั่งของ DevelopCraft · Survival Classic SMP\n\n");
        b.append("บอตปรับลำดับการใช้คำสั่งจากผลตอบกลับของเซิร์ฟเวอร์และเมนูที่เปิดขึ้น ข้อมูลนี้เก็บอยู่ในเครื่อง\n\n");
        b.append("**F7** เริ่มหรือหยุดการเรียนคำสั่งดูข้อมูล สูงสุด 4 คำสั่งต่อรอบ  \n**F8** เริ่มหรือหยุด VPT บอตอาจใช้คำสั่งดูข้อมูลก่อนเดิน  \n**F9 สองครั้งภายใน 4 วินาที** สั่ง /rtp เพื่อไปโลกหาของ บอตหยุดเดินและรอผล ต้องกด F8 เองหากจะเดินต่อ\n\n");
        b.append("## ผลการเรียนรู้\n\n| คำสั่ง | หน้าที่ | ผลล่าสุด | สำเร็จ / ครั้งที่ลอง |\n|---|---|---|---:|\n");
        for(String cmd:NAMES){
            Skill s=map.get(cmd);if(s==null)continue;
            b.append("| /").append(cmd).append(" | ").append(TASKS[NAMES.indexOf(cmd)]).append(" | ").append(summary(s)).append(" | ").append(s.ok).append(" / ").append(s.ok+s.bad+s.unclear).append(" |\n");
        }
        Skill w=map.get("warplist");
        if(!w.destinations.isEmpty())b.append("\nจุดวาร์ปที่พบจาก /warplist ได้แก่ ").append(String.join(" · ",w.destinations)).append("\n");
        b.append("\nเซิร์ฟเวอร์แนะนำ /playerwarp help สำหรับดูวิธีสร้างจุดวาร์ปให้เพื่อนเข้าชม\n");
        for(String source:List.of("guide","menu","help","tree")){
            List<String> names=new ArrayList<>();
            for(var e:map.entrySet())if(e.getValue().sources.contains(source))names.add("/"+e.getKey());
            if(!names.isEmpty())b.append("\n## ").append(source.equals("tree")?"คำสั่งที่พบในรายการแนะนำของเซิร์ฟเวอร์":"คำสั่งที่พบจาก /"+source).append("\n\n").append(String.join(" · ",names)).append("\n");
        }
        b.append("\nการพบชื่อคำสั่งไม่ได้ยืนยันสิทธิ์ใช้งาน โหมดเรียนคำสั่งไม่กดซื้อขาย ไม่ส่งเงิน ไม่กดรับของ และไม่ส่งแชตหาผู้เล่นอื่น\n");
        write(report,b.toString());dirty=false;
    }
}


