import java.nio.file.*;
import java.util.*;
public class TestCommands{
    public static void main(String[] args)throws Exception{
        Path tmp=Files.createTempDirectory("book-test-");
        Path file=tmp.resolve("memory.json"),doc=tmp.resolve("learn.md");
        var b=new CommandBook(file,doc);
        b.advertise(List.of("rtp","pay","guide","menu","warplist","balance","bal","ping","rules","login","register"));
        long now=System.currentTimeMillis();
        assert "guide".equals(b.choose(true,Set.of(),now));
        b.discover("ดู /help /rtp /pay /login /register /bad_command /menu:foo /tell","guide");
        assert !b.map.containsKey("login")&&!b.map.containsKey("register")&&!b.map.containsKey("bad_command");
        b.learn("guide","ok.menu",now);
        String w="รายการจุดวาร์ป: (1-5 จาก 5)\n[afk] • [crate] • [crates] • [fish_event] • [loykra]";
        b.warpNames(w);
        assert b.map.get("warplist").destinations.size()==5;
        assert "ok.warps".equals(CommandBook.reply("warplist",w));
        b.learn("warplist",CommandBook.reply("warplist",w),now);
        b.learn("balance",CommandBook.reply("balance","Unknown or incomplete command"),now);
        assert CommandBook.reply("balance","คุณยังมีภารกิจรายวันที่ต้องทำให้เสร็จ!")==null;
        assert "waiting".equals(CommandBook.reply("rtp","ระบบกำลังจะวาร์ปคุณในอีก 5 วินาที กรุณายืนอยู่นิ่งๆ…"));
        assert "ok.teleport".equals(CommandBook.reply("rtp","วาร์ปเรียบร้อยแล้ว!"));
        assert "bad.cancelled".equals(CommandBook.reply("rtp","ยกเลิกการวาร์ปแล้ว—เนื่องจากคุณเคลื่อนที่!"));
        b.save();
        var c=new CommandBook(file,doc);
        c.advertise(List.of("balance","bal","rtp","menu","warplist","guide","pay"));
        assert "warplist".equals(c.choose(false,Set.of(),now+1000000));
        assert c.map.get("balance").bad==1&&!c.map.get("rtp").verified();
        assert c.map.get("warplist").destinations.contains("fish_event");
        Set<String> used=new HashSet<>();
        while(true){
          String name=c.choose(true,used,now+1000000);
          if(name==null)break;
          assert CommandBook.READ.contains(name)&&!name.equals("balance")&&used.add(name);
        }
        assert used.contains("bal")&&!used.contains("rtp");
        for(double speed:new double[]{0.1,0.22,0.36,0.5,0.62}){
            double radius=TerrainGuard.margin(speed);
            for(double x=0;x<16;x+=0.05){
                if(TerrainGuard.near(x,0.5,12,0,radius)){
                    assert x+0.35+speed*8<12;
                    break;
                }
            }
        }
        assert TerrainGuard.near(-3.4,-3.4,-1,-1,3.6);
        assert !TerrainGuard.near(-5.7,-5.7,-1,-1,3.6);
        assert TerrainGuard.tooDeep(true,false,false,false);
        assert !TerrainGuard.tooDeep(true,true,false,false);
        System.out.println("PASS hazard geometry, drop detection, discovery, filtering, reply matching, cooldown, fallback, persistence, learned reuse and RTP hold");
    }
}
