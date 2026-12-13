import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.inventory.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import static net.minecraft.core.Direction.*;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

public final class DiamondMiner implements Expedition.Skill {
 Minecraft m;LocalPlayer p;ClientLevel w;Inventory inv;
 static final Direction[] DIR={NORTH,EAST,SOUTH,WEST};
 static final Set<String> NATURAL=Set.of(("stone deepslate tuff granite diorite andesite calcite dripstone_block dirt dirt_path coarse_dirt grass_block podzol mycelium rooted_dirt moss_block mud blackstone basalt ancient_debris nether_gold_ore nether_quartz_ore soul_soil soul_sand gravel sand red_sand sandstone red_sandstone clay snow snow_block packed_mud netherrack terracotta coal_ore iron_ore gold_ore copper_ore lapis_ore redstone_ore diamond_ore emerald_ore deepslate_coal_ore deepslate_iron_ore deepslate_gold_ore deepslate_copper_ore deepslate_lapis_ore deepslate_redstone_ore deepslate_diamond_ore deepslate_emerald_ore short_grass tall_grass fern large_fern vine hanging_roots pale_hanging_moss small_dripleaf bush leaf_litter wildflowers dead_bush open_eyeblossom dandelion poppy").split(" "));
 BlockPos here, move, mine, table, stove, spot, locked, lastBase;
 int ticks, mined, moved, blocked, idle, phase, aimWait, await, output, recipe, placements, smelted, hold, stall, lastFood, dirChanges;
 String state="Survey", lastMsg="",reason="",request="",making="", lastScene="";
 Direction heading=EAST;
 long time, nextLog, action, mineBegin, lastCraft, lastStep, lastSave, motionStart, lastClick;
 boolean attacking, using, intoCave;
 Set<BlockPos> rejected=new HashSet<>(), knownTrees=new HashSet<>();
 final Map<BlockPos,Integer> seen=new HashMap<>();
 final Deque<int[]> clicks=new ArrayDeque<>();
 File memory;
 static String name(ItemStack st){return st.isEmpty()?"air":BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();}
 String name(int i){return name(inv.getItem(i));}
 BlockState bs(BlockPos a){return w.getBlockState(a);}
 String at(BlockPos a){return BuiltInRegistries.BLOCK.getKey(bs(a).getBlock()).getPath();}
 String id(BlockPos a){return a==null?"-":a.getX()+","+a.getY()+","+a.getZ();}
 BlockPos parse(String s){if(s==null||s.equals("-"))return null;String[] xyz=s.split(",");return new BlockPos(Integer.parseInt(xyz[0]),Integer.parseInt(xyz[1]),Integer.parseInt(xyz[2]));}
 void log(String s){Expedition.info(s);}
 void restore()throws Exception{
   Properties v=new Properties();if(!memory.exists())return;
   try(var in=new FileInputStream(memory)){v.load(in);}
   var a=parse(v.getProperty("pos"));if(a==null||dist(a)>12)return;
   table=parse(v.getProperty("table"));stove=parse(v.getProperty("stove"));
   heading=Direction.valueOf(v.getProperty("dir","EAST").toUpperCase(Locale.ROOT));
   phase=Integer.parseInt(v.getProperty("phase","0"));mined=Integer.parseInt(v.getProperty("mined","0"));
   moved=Integer.parseInt(v.getProperty("steps","0"));intoCave=phase>0;
 }
 void save(){
   try{Properties v=new Properties();v.setProperty("pos",id(here));v.setProperty("table",id(table));v.setProperty("stove",id(stove));v.setProperty("dir",heading.name());v.setProperty("phase",""+phase);v.setProperty("mined",""+mined);v.setProperty("steps",""+moved);try(var out=new FileOutputStream(memory)){v.store(out,"local mining route");}}catch(Exception ignored){}
 }
 public void begin(Minecraft mc)throws Exception{
   m=mc;p=m.player;w=m.level;inv=p.getInventory();here=p.blockPosition();time=System.currentTimeMillis();
   memory=Expedition.base().resolve(hell()?"nether-route.properties":"route.properties").toFile();restore();if(hell())phase=2;
   lastStep=time;log("Planner v2 Y="+here.getY()+" phase="+phase+" "+bag());
   snapshot();
 }
 String bag(){StringBuilder b=new StringBuilder();for(var e:net.minecraft.world.entity.EquipmentSlot.values())if(e.isArmor()&&name(p.getItemBySlot(e)).startsWith("diamond_"))b.append("5"+e.ordinal()+"="+name(p.getItemBySlot(e))+"*1 ");for(int i=0;i<36;i++)if(!inv.getItem(i).isEmpty())b.append(i+"="+name(i)+"*"+inv.getItem(i).getCount()+(inv.getItem(i).getMaxDamage()>0?"("+dur(i)+")":"")+" ");return b.toString();}
 void snapshot(){
   try{
     StringBuilder b=new StringBuilder();
     b.append("here "+id(here)+" "+p.getX()+"/"+p.getY()+"/"+p.getZ()+" eyes "+p.getEyeY()+" yaw "+p.getYRot()+" pitch "+p.getXRot()+" state "+state+" move "+id(move)+" dig "+id(mine)+" tables "+id(table)+" "+id(stove)+" facing "+heading+" "+request+" "+making+"\n"+bag()+"\n");
     if(m.hitResult instanceof BlockHitResult h)b.append("hit "+id(h.getBlockPos())+" "+h.getDirection()+" "+at(h.getBlockPos())+"\n");
     if(m.gui.screen()!=null){
       b.append(m.gui.screen().getClass().getSimpleName()+" "+name(p.containerMenu.getCarried())+"\n");
       for(int i=0;i<p.containerMenu.slots.size();i++){var st=p.containerMenu.getSlot(i).getItem();if(!st.isEmpty())b.append(i+"="+name(st)+"*"+st.getCount()+" ");}
       b.append("\n");
     }
     for(int y=2;y>=-2;y--){
       b.append("Y"+y+"\n");
       for(int z=-2;z<=2;z++){for(int x=-2;x<=2;x++){
         var t=here.offset(x,y,z);String n=at(t);
         if(n.endsWith("_ore")&&sight(t)==null)n="rock";
         b.append(n+" ");
       }b.append("\n");}
     }
     for(var e:w.entitiesForRendering())if(e instanceof ItemEntity it&&needDrop(name(it.getItem()))&&it.distanceToSqr(p)<256)b.append("item "+name(it.getItem())+"*"+it.getItem().getCount()+" "+id(it.blockPosition())+" age "+it.tickCount+"\n");
     Files.writeString(Expedition.base().resolve("survey.txt"),b.toString());
   }catch(Exception e){}
 }
 int qty(String type){int total=0;for(int i=0;i<36;i++)if(matches(name(i),type))total+=inv.getItem(i).getCount();return total;}
 boolean matches(String n,String type){
   return switch(type){
    case "log" -> n.endsWith("_log")&&!n.startsWith("stripped_");
    case "plank" -> n.endsWith("_planks");
    case "cobble" -> n.equals("cobblestone")||n.equals("cobbled_deepslate");
    case "soil" -> n.equals("dirt")||n.equals("cobblestone")||n.equals("cobbled_deepslate");
    case "meal" -> Set.of("apple","bread","cooked_beef","cooked_chicken","baked_potato","cooked_porkchop","carrot","sweet_berries","melon_slice","cooked_mutton").contains(n);
    default -> n.equals(type);
   };
 }
 int dur(int i){var s=inv.getItem(i);return s.getMaxDamage()-s.getDamageValue();}
 int find(String type){
    for(int i=0;i<36;i++)if(matches(name(i),type)&&(!type.endsWith("_pickaxe")||dur(i)>1||i!=1&&type.equals("stone_pickaxe")&&dur(i)==1))return i;
    return -1;
 }
 int tools(String n){int q=0;for(int i=0;i<36;i++)if(name(i).equals(n))q+=Math.max(0,dur(i)-(i!=1&&n.equals("stone_pickaxe")?0:1));return q;}
 double dist(BlockPos x){return Math.sqrt(p.distanceToSqr(Vec3.atCenterOf(x)));}
 boolean air(BlockPos x){return bs(x).isAir();}
 boolean clear(BlockPos a){return !danger(a)&&bs(a).getCollisionShape(w,a).isEmpty();}
 boolean danger(BlockPos a){
    BlockState s=bs(a);if(!s.getFluidState().isEmpty())return true;Block b=s.getBlock();
    return b==Blocks.CAMPFIRE||b==Blocks.SOUL_CAMPFIRE||b==Blocks.FIRE||b==Blocks.SOUL_FIRE||b==Blocks.LAVA||b==Blocks.MAGMA_BLOCK||b==Blocks.CACTUS||b==Blocks.SWEET_BERRY_BUSH||b==Blocks.WITHER_ROSE||b==Blocks.POWDER_SNOW||b==Blocks.POINTED_DRIPSTONE||b==Blocks.NETHER_PORTAL;
 }
 boolean floor(BlockPos a){return !danger(a)&&bs(a).isCollisionShapeFullBlock(w,a)&&!(bs(a).getBlock() instanceof FallingBlock && air(a.below()));}
 boolean walkable(BlockPos a){return w.isLoaded(a)&&floor(a.below())&&clear(a)&&clear(a.above())&&!danger(a.above(2));}
 boolean natural(BlockPos a){String n=at(a);return NATURAL.contains(n)||n.endsWith("_leaves")||n.endsWith("_terracotta")&&!n.endsWith("_glazed_terracotta")||knownTrees.contains(a)&&matches(n,"log")||a.equals(table)&&n.equals("crafting_table")||a.equals(stove)&&n.equals("furnace");}
 BlockHitResult ray(Vec3 v){return w.clip(new ClipContext(p.getEyePosition(),v,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));}
 boolean canSee(BlockPos a,Vec3 v){
    if(p.getEyePosition().distanceTo(v)>p.blockInteractionRange()-.04)return false;
    var h=ray(v);return h.getType()==HitResult.Type.BLOCK&&h.getBlockPos().equals(a);
 }
 Vec3 sight(BlockPos a){
    var c=Vec3.atCenterOf(a);if(p.getEyePosition().distanceTo(c)>p.blockInteractionRange()+.75)return null;
    if(canSee(a,c))return c;
    for(Direction d:Direction.values()){var v=c.relative(d,.46);if(canSee(a,v))return v;}
    for(double x:new double[]{-.44,.44})for(double y:new double[]{-.42,.42})for(double z:new double[]{-.44,.44}){var v=c.add(x,y,z);if(canSee(a,v))return v;}
    return null;
 }
 double wrap(double v){return v-360*Math.floor((v+180)/360);}
 boolean look(Vec3 v){
   double x=v.x()-p.getX(),y=v.y()-p.getEyeY(),z=v.z()-p.getZ();
   double da=wrap(Math.toDegrees(Math.atan2(-x,z))-p.getYRot());
   double db= -Math.toDegrees(Math.atan2(y,Math.hypot(x,z)))-p.getXRot();
   if(Math.abs(da)+Math.abs(db)<.14)return true;
   p.turn(Math.clamp(da,-27,27)/.15,Math.clamp(db,-19,19)/.15);
   return Math.abs(da)<1&&Math.abs(db)<1;
 }
 void walk(boolean go,boolean jump,boolean sneak){
    var o=m.options;
    o.keyUp.setDown(go);o.keyDown.setDown(false);o.keyRight.setDown(false);o.keyLeft.setDown(false);o.keyJump.setDown(jump);o.keyShift.setDown(sneak);
 }
 void stopDig(){m.options.keyAttack.setDown(false);if(attacking&&m.gameMode!=null)m.gameMode.stopDestroyBlock();attacking=false;mine=null;}
 void rest(){walk(false,false,false);stopDig();}
 public void close(Minecraft mc){rest();save();snapshot();}
 void stop(String s){reason=s;rest();}
 boolean equip(String n){
    int i=find(n);
    if(i<0){stop("Need "+n);return false;}
    if(i>=9){
       int target=7;
       for(int j=0;j<9;j++)if(inv.getItem(j).isEmpty()){target=j;break;}
       if(p.containerMenu!=p.inventoryMenu){stop("Close menu before selecting");return false;}
       m.gameMode.handleContainerInput(0,i,target,ContainerInput.SWAP,p);await=5;return false;
    }
    if(inv.getSelectedSlot()!=i){stopDig();inv.setSelectedSlot(i);await=2;return false;}
    return true;
 }
 boolean hand(){
    if(inv.getSelectedItem().isEmpty()||name(inv.getSelectedSlot()).equals("dirt")||name(inv.getSelectedSlot()).equals("torch"))return true;
    for(String n:List.of("air","dirt","torch","cobblestone","log"))if(find(n)>=0&&find(n)<9)return equip(n);
    return true;
 }
 void dig(BlockPos a){
    walk(false,false,false);String n=at(a);state="Mine "+n;
    if(air(a)){stopDig();return;}
    if(!natural(a)||danger(a)||a.equals(here.below())){stop("Not natural or unsafe "+n);return;}
    Vec3 target=sight(a);
    if(target==null){stopDig();await=4;return;}
    if(mine!=null&&!mine.equals(a))stopDig();
    if(bs(a).requiresCorrectToolForDrops()||n.equals("furnace")){
      String tool=n.contains("diamond_ore")||n.contains("gold_ore")||n.contains("redstone_ore")||n.contains("emerald_ore")?"iron_pickaxe":"stone_pickaxe";
      if((find(tool)<0||n.contains("deepslate")&&tools("iron_pickaxe")>52)&&!tool.equals("iron_pickaxe")&&find("iron_pickaxe")>=0)tool="iron_pickaxe";
      if(n.equals("ancient_debris")||!hell()&&tools("diamond_pickaxe")>155)tool="diamond_pickaxe";
      if(n.equals("ancient_debris")&&tools("diamond_pickaxe")<=10){stop("Reserve diamond tool");return;}
      if(find(tool)<0){stop("Need "+tool);return;}
      if(!equip(tool))return;
      if(n.contains("diamond_ore")&&!inv.getSelectedItem().isCorrectToolForDrops(bs(a))){stop("Wrong tool for diamond");return;}
    }else if(!hand())return;
    if(!look(target)){m.options.keyAttack.setDown(false);return;}
    if(!(m.hitResult instanceof BlockHitResult h)||h.getType()!=HitResult.Type.BLOCK||!h.getBlockPos().equals(a)){
       m.options.keyAttack.setDown(false);if(++aimWait>25)stop("Aim blocked "+n);return;
    }
    aimWait=0;
    if(mine==null){mine=a;mineBegin=time;attacking=false;}
    if(time-mineBegin>10000){if(++stall>4){stop("Mining blocked "+n);return;}rest();await=24;return;}
    attacking=true;lastScene=n;m.options.keyAttack.setDown(true);
 }
 void go(BlockPos dest){
   stopDig();
   if(move==null||!move.equals(dest)){move=dest;motionStart=time;}
   double dx=dest.getX()+.5-p.getX(),dz=dest.getZ()+.5-p.getZ(),d=Math.hypot(dx,dz);
   state="Step Y "+dest.getY();
   if(time-motionStart>5000){if(++stall>4){stop("Path stalled "+id(dest));return;}rejected.add(dest);move=null;rest();return;}
   if(d<.15||d<.32&&p.getDeltaMovement().horizontalDistance()>.085||here.equals(dest)&&d<.33){
      walk(false,false,false);
      if(p.onGround()&&here.equals(dest)&&p.getDeltaMovement().horizontalDistance()<.045){
        moved++;seen.merge(dest,1,Integer::sum);move=null;lastStep=time;dirChanges=0;
      }
      return;
   }
   if(!walkable(dest)||d>1.95){move=null;walk(false,false,false);return;}
   boolean up=dest.getY()>here.getY();
   var point=new Vec3(dest.getX()+.5,p.getEyeY()-d*.25,dest.getZ()+.5);
   if(!look(point)){walk(false,false,false);return;}
   walk(true,up&&p.onGround(),false);
 }

 boolean hasTable(){return table!=null&&at(table).equals("crafting_table")&&sight(table)!=null;}
 boolean hasStove(){return stove!=null&&at(stove).equals("furnace")&&sight(stove)!=null;}
 void use(BlockPos a,boolean place){
    rest();
    Vec3 v=place?Vec3.atCenterOf(a).add(0,.495,0):sight(a);
    if(v==null||!canSee(a,v)){stop("Use target blocked");return;}
    if(!look(v))return;
    if(!(m.hitResult instanceof BlockHitResult h)||!h.getBlockPos().equals(a)||(place&&h.getDirection()!=UP)){
      if(++aimWait>30)stop("Place aim");return;
    }
    if(++placements>6){stop("Use failed");return;}
    aimWait=0;m.gameMode.useItemOn(p,MAIN_HAND,h);p.swing(MAIN_HAND,inv.getSelectedItem().getInteractAnimation(),false);await=9;
 }
 void station(String s){
    rest();state="Place "+s;

    for(int dy:new int[]{0,1,-1})for(Direction d:new Direction[]{heading.getOpposite(),heading.getClockWise(),heading.getCounterClockWise(),heading}){
       var a=here.relative(d).above(dy);
       if(p.getBoundingBox().intersects(new AABB(a))||a.below().equals(table)||a.below().equals(stove)||at(a.below()).equals("crafting_table")||at(a.below()).equals("furnace")||!air(a)||!floor(a.below())||!canSee(a.below(),Vec3.atCenterOf(a.below()).add(0,.495,0)))continue;
       if(!equip(s))return;if(s.equals("crafting_table"))table=a;else stove=a;
       use(a.below(),true);save();return;
    }
    for(Direction d:new Direction[]{heading.getClockWise(),heading.getCounterClockWise(),heading,heading.getOpposite()}){
       var a=here.relative(d);
       if(!floor(a.below())||a.equals(table)||a.equals(stove)||danger(a)||danger(a.above()))continue;
       var target=air(a.above())?a:a.above();
       if(canRemove(target)&&!at(target).endsWith("_ore")){dig(target);return;}
    }
    for(int r=1;r<=3;r++)for(int dy:new int[]{0,-1,1})for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
        if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
        var a=here.offset(x,dy,z);
        if(p.getBoundingBox().intersects(new AABB(a))||!floor(a.below())||a.below().equals(table)||a.below().equals(stove)||a.equals(stove)&&at(a).equals("furnace")||a.equals(table)&&at(a).equals("crafting_table"))continue;
        if(!air(a)){if(clear(a)&&canRemove(a)){dig(a);return;}continue;}
        if(!canSee(a.below(),Vec3.atCenterOf(a.below()).add(0,.495,0)))continue;
        if(!equip(s))return;if(s.equals("crafting_table"))table=a;else stove=a;
        use(a.below(),true);save();return;
    }
    stop("No place for "+s);
 }
 void click(int slot,int button,int kind){clicks.addLast(new int[]{slot,button,kind});}
 void perform(int[] c){
    var menu=p.containerMenu;
    if(c[0]<0||c[0]>=menu.slots.size()){stop("Invalid inventory slot");return;}
    m.gameMode.handleContainerInput(menu.containerId,c[0],c[1],c[2]==1?ContainerInput.QUICK_MOVE:ContainerInput.PICKUP,p);
    lastClick=time;
 }
 int inputSlot(String n){
    var menu=p.containerMenu;
    for(int i=0;i<menu.slots.size();i++){
        var s=menu.getSlot(i);
        if(s.container==inv&&s.getContainerSlot()<36&&matches(name(s.getItem()),n))return i;
    }
    return -1;
 }
 void ingredient(String n,int... cells){
    var menu=p.containerMenu;int j=0;
    for(int i=0;i<menu.slots.size()&&j<cells.length;i++){
        var slot=menu.getSlot(i);var stack=slot.getItem();
        if(slot.container!=inv||slot.getContainerSlot()>=36||!matches(name(stack),n))continue;
        click(i,0,0);int used=0;
        while(used<stack.getCount()&&j<cells.length){click(cells[j++],1,0);used++;}
        if(used<stack.getCount())click(i,0,0);
    }
    if(j!=cells.length){clicks.clear();stop("Not enough "+n);}
 }
 void craft(String n){
    rest();state="Craft "+n;
    boolean small=Set.of("plank","stick","crafting_table","torch").contains(n);
    if(!small&&!hasTable()){
      if(qty("crafting_table")>0)station("crafting_table");
      else if(qty("plank")>=4)craft("crafting_table");
      else if(qty("log")>0)craft("plank");
      else stop("Need table");
      return;
    }
    if(!small){
      if(!hand())return;
      use(table,false);if(await==0)return;
    }else{m.gui.setScreen(new InventoryScreen(p));await=3;}
    making=n;lastCraft=time;recipe=0;output=qty(n);request=small?"inv":"table";
 }
 int resets;
 void resetGrid(){
   rest();state="Restoring materials";var g=p.containerMenu;
   if(emptyCount()<4||++resets>9){stop("Review craft grid");return;}
   if(!g.getCarried().isEmpty()){
      for(var slot:g.slots)if(slot.container==inv&&!slot.hasItem()&&slot.getContainerSlot()<36){
          perform(new int[]{slot.index,0,0});await=11;return;
      }
      stop("No room for materials");return;
   }
   p.closeContainer();making="";request="";recipe=0;placements=0;clicks.clear();await=13;lastCraft=time;
   log("Returned crafting grid to inventory");
 }
 void gui(){
    rest();state="Craft "+making;
    if(time-lastCraft>85000){stop("Craft timeout "+making);return;}
    if(m.gui.screen()==null){
       if(time-lastCraft<1500)return;
       making="";request="";clicks.clear();return;
    }
    if(!(request.equals("inv")&&m.gui.screen() instanceof InventoryScreen||request.equals("table")&&m.gui.screen() instanceof CraftingScreen||
      request.equals("furnace")&&m.gui.screen() instanceof FurnaceScreen)){stop("Unexpected menu");return;}
    if(time-lastClick<320)return;
    var menu=p.containerMenu;
    if(!clicks.isEmpty()){perform(clicks.removeFirst());return;}
    if(!menu.getCarried().isEmpty()){
        if(time-lastClick<1900)return;
        if(request.equals("table")||request.equals("inv")){resetGrid();return;}
        stop("Craft cursor occupied");return;
    }
    if(request.equals("furnace")){
        var f=(AbstractFurnaceMenu)menu;state="Smelt iron "+qty("iron_ingot")+"/3";
        if(!f.getSlot(2).getItem().isEmpty()){perform(new int[]{2,0,1});await=3;return;}
        int required=hell()?4:3;
        String input=making.equals("netherite_scrap")?"ancient_debris":making.equals("gold_ingot")?"raw_gold":"raw_iron";
        state="Smelt "+input+" "+qty(making)+"/"+required;
        if(qty(making)>=required){finishCraft();return;}
        if(f.getSlot(0).getItem().isEmpty()&&qty(input)>0){
           int count=Math.min(required-qty(making),qty(input));
           ingredient(input,new int[count]);return;
        }
        if(f.getSlot(1).getItem().isEmpty()&&!f.isLit()){
           String fuel=qty("coal")>0?"coal":"plank";
           int count=fuel.equals("coal")?1:Math.min(hell()?3:2,qty("plank"));
           if(count==0){stop("Need furnace fuel");return;}
           int[] slots=new int[count];Arrays.fill(slots,1);ingredient(fuel,slots);return;
        }
        return;
    }
    if(recipe==0){
        placements=0;recipe=1;
        switch(making){
           case "plank" -> ingredient("log",1);
           case "torch" -> {ingredient("coal",1);ingredient("stick",3);}
           case "stick" -> ingredient("plank",1,3);
           case "crafting_table" -> ingredient("plank",1,2,3,4);
           case "netherite_ingot" -> {ingredient("netherite_scrap",1,2,3,4);ingredient("gold_ingot",5,6,7,8);}
           case "furnace" -> ingredient("cobble",1,2,3,4,6,7,8,9);
           case "diamond_boots" -> ingredient("diamond",1,3,4,6);
           case "diamond_helmet" -> ingredient("diamond",1,2,3,4,6);
           case "diamond_chestplate" -> ingredient("diamond",1,3,4,5,6,7,8,9);
           case "diamond_leggings" -> ingredient("diamond",1,2,3,4,6,7,9);
           case "diamond_pickaxe" -> {ingredient("diamond",1,2,3);ingredient("stick",5,8);}
           case "diamond_shovel" -> {ingredient("diamond",2);ingredient("stick",5,8);}
           case "diamond_axe" -> {ingredient("diamond",1,2,4);ingredient("stick",5,8);}
           case "diamond_hoe" -> {ingredient("diamond",1,2);ingredient("stick",5,8);}
           case "diamond_sword" -> {ingredient("diamond",2,5);ingredient("stick",8);}
           case "stone_pickaxe","iron_pickaxe" -> {
              ingredient(making.startsWith("stone")?"cobble":"iron_ingot",1,2,3);
              if(reason.isEmpty())ingredient("stick",5,8);
           }
           default -> stop("Missing recipe");
        }
        return;
    }
    if(recipe==1){
       if(!matches(name(menu.getSlot(0).getItem()),making)){
          if(time-lastClick>2400)resetGrid();return;
       }
       perform(new int[]{0,0,1});recipe=2;await=4;return;
    }
    if(qty(making)<=output){if(time-lastClick>2000)stop("No craft result");return;}
    finishCraft();
 }
 void finishCraft(){
    log("Crafted "+making+" qty="+qty(making));p.closeContainer();making="";request="";recipe=0;placements=0;await=5;save();
 }
 void smelt(){
    if(!hasStove()){
        if(qty("furnace")>0)station("furnace");
        else if(qty("cobble")>=8)craft("furnace");
        else stop("Need furnace cobble");
        return;
    }
    rest();
    if(!hand())return;
    use(stove,false);if(await==0)return;
    making=hell()?(qty("netherite_scrap")<4?"netherite_scrap":"gold_ingot"):"iron_ingot";request="furnace";lastCraft=time;placements=0;
 }
 int emptyCount(){int n=0;for(int i=0;i<36;i++)if(inv.getItem(i).isEmpty())n++;return n;}
 BlockPos resumeTunnel;
 boolean toWorkshop(BlockPos target,boolean toTable){
    Map<BlockPos,BlockPos> parent=new HashMap<>();
    ArrayDeque<BlockPos> q=new ArrayDeque<>();q.add(here);parent.put(here,here);
    BlockPos best=null;double score=here.distSqr(target);
    while(!q.isEmpty()&&parent.size()<2400){
       var b=q.remove();
       if(b.distSqr(target)<score){best=b;score=b.distSqr(target);}
       if(score<=(toTable?1:0))break;
       for(var d:DIR)for(int dy:new int[]{0,-1,1}){
          var a=b.relative(d).above(dy);
          if(parent.containsKey(a)||!walkable(a)||dy>0&&!clear(b.above(2))||dy<0&&!clear(a.above(2)))continue;
          if(Math.abs(a.getY()-here.getY())>4||a.distSqr(here)>16384)continue;
          parent.put(a,b);q.add(a);
       }
    }
    if(best==null){
       if(here.getY()<target.getY()&&clear(here.above(2))){
         for(var dir:DIR){
           var a=here.relative(dir).above();
           if(clear(a.above())&&clear(a.above(2))&&floor(a.below())&&canRemove(a)){dig(a);return true;}
         }
       }
       for(var c:parent.keySet())if(c.getY()<target.getY()&&clear(c.above(2))&&here.distSqr(c)<10)for(var dir:DIR){
          var a=c.relative(dir).above();if(clear(a.above())&&clear(a.above(2))&&floor(a.below())&&canRemove(a)){dig(a);return true;}
       }
       stop("No safe path to workshop");return true;
    }
    while(!parent.get(best).equals(here))best=parent.get(best);
    go(best);return true;
 }
 boolean hell(){return w.dimension().equals(Level.NETHER);}
 boolean have(String n){
    if(qty(n)>0)return true;
    for(var e:net.minecraft.world.entity.EquipmentSlot.values())if(e.isArmor()&&name(p.getItemBySlot(e)).equals(n))return true;
    return false;
 }
 boolean dressed(){
   for(var k:List.of("helmet","chestplate","leggings","boots","pickaxe","axe","shovel","hoe","sword"))if(!have("diamond_"+k))return false;
   return true;
 }
 boolean wear(){
    var slots=new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET};
    String[] a={"helmet","chestplate","leggings","boots"};
    for(int i=0;i<4;i++){
       int j=find("diamond_"+a[i]);
       if(j<0||!p.getItemBySlot(slots[i]).isEmpty()||failedArmor.contains(i))continue;
       rest();failedArmor.add(i);
       m.gameMode.handleContainerInput(0,j<9?36+j:j,0,ContainerInput.QUICK_MOVE,p);await=8;return true;
    }
    return false;
 }
 final Set<Integer> failedArmor=new HashSet<>();
 long saleAt,saleClick,previousSale;
 boolean selling;
 int staged;
 boolean rock(ItemStack s){
   if(s.isEmpty()||s.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME))return false;
   if(!Set.of("cobbled_deepslate","cobblestone","tuff","granite","diorite","andesite","leaf_litter","netherrack","blackstone","basalt").contains(name(s)))return false;
   var lore=s.get(net.minecraft.core.component.DataComponents.LORE);
   return lore==null||lore.lines().stream().allMatch(t->t.getString().isBlank()||t.getString().startsWith("ราคา:"));
 }
 boolean surplus(int i){
    var st=inv.getItem(i);
    if(!rock(st))return false;
    String n=name(st);int reserve=(n.equals("cobblestone")||n.equals("cobbled_deepslate")||n.equals("netherrack"))?64:0;
    return qty(n)-st.getCount()>=reserve;
 }
 boolean sale(){
    if(!selling&&!Expedition.allowSale)return false;
    if(!selling){
       if(emptyCount()>3||m.gui.screen()!=null||!p.onGround()||p.getHealth()<19)return false;
       if(previousSale>0&&time-previousSale<80000)return false;
       if(m.getConnection().getCommands().getRoot().getChild("sell")==null)return false;
       for(int i=0;i<36;i++)if(surplus(i)){
          rest();
          if(i>=9){m.gameMode.handleContainerInput(0,i,7,ContainerInput.SWAP,p);await=6;return true;}
          if(inv.getSelectedSlot()!=i){inv.setSelectedSlot(i);await=4;return true;}
          if(!rock(inv.getSelectedItem()))return false;
          m.getConnection().sendCommand("sell");saleAt=time;selling=true;staged=0;
          state="Sell surplus stone";log("Auto sell opened");return true;
       }
       return false;
    }
    rest();
    if(time-saleAt>25000){stop("Sell timeout");return true;}
    if(m.gui.screen()==null){if(time-saleAt>4500)stop("Sell unavailable");return true;}
    if(!(m.gui.screen() instanceof ContainerScreen scr)||!scr.getTitle().getString().equals("วางไอเทมในช่องนี้เพื่อขาย")){
       stop("Unexpected sale screen");return true;
    }
    var menu=p.containerMenu;
    if(time-saleAt<1300||time-saleClick<500)return true;
    if(!menu.getCarried().isEmpty()||menu.slots.size()!=90||!menu.getSlot(53).getItem().is(Items.BRICK)){stop("Sell menu changed");return true;}
    for(int i=0;i<45;i++)if(menu.getSlot(i).hasItem()&&!rock(menu.getSlot(i).getItem())){stop("Unexpected sale contents");return true;}
    for(var s:menu.slots)if(s.container==inv&&s.hasItem()&&surplus(s.getContainerSlot())&&rock(s.getItem())&&staged<30){
       saleClick=time;staged++;m.gameMode.handleContainerInput(menu.containerId,s.index,0,ContainerInput.QUICK_MOVE,p);return true;
    }
    p.closeContainer();await=12;previousSale=time;selling=false;lastStep=time;
    log("Auto sell finished stacks="+staged);return true;
 }
 boolean soloNether(){
    if(!dressed()){stop("Check diamond set");return true;}
    if(qty("netherite_ingot")>0){stop("Netherite ingot acquired");return true;}
    if(qty("ancient_debris")+qty("netherite_scrap")>=4){
        if(qty("gold_ingot")+qty("raw_gold")<4){stop("Debris collected, need gold");return true;}
        if(qty("plank")<6&&qty("log")>0){craft("plank");return true;}
        if(!hasTable()&&qty("crafting_table")==0&&qty("plank")<4){stop("Debris collected, need wood");return true;}
        if(qty("netherite_scrap")<4||qty("gold_ingot")<4){
           if(qty("coal")==0&&qty("plank")==0){stop("Debris collected, need fuel");return true;}
           smelt();return true;
        }
        craft("netherite_ingot");return true;
    }
    if(tools("diamond_pickaxe")<15){stop("Reserve diamond tool");return true;}
    if(tools("stone_pickaxe")<10&&tools("iron_pickaxe")<10){
       if(qty("stick")>=2&&qty("cobble")>=3&&(hasTable()||qty("plank")>=4||qty("crafting_table")>0)){craft("stone_pickaxe");return true;}
       stop("Need more mining tools");return true;
    }
    return false;
 }


 boolean gear(){
   if(qty("diamond_pickaxe")==0||!have("diamond_helmet"))return false;
   if(have("diamond_chestplate")&&have("diamond_leggings")&&have("diamond_boots")&&!hasTable()){
      int need=(have("diamond_sword")?0:2)+(have("diamond_axe")?0:3)+(have("diamond_shovel")?0:1)+(have("diamond_hoe")?0:2);
      if(qty("diamond")<need)return false;
   }
   String[] names={"chestplate","leggings","boots","sword","axe","shovel","hoe"};
   int[] cost={8,7,4,2,3,1,2}, shafts={0,0,0,1,2,2,2};
   for(int i=0;i<names.length;i++){
      var n="diamond_"+names[i];
      if(have(n))continue;
      if(qty("diamond")<cost[i])return false;
      if(!hasTable()&&qty("crafting_table")==0&&qty("plank")<4&&qty("log")==0){stop("Need workbench materials");return true;}
      if(shafts[i]>qty("stick")){
          if(qty("plank")>=2)craft("stick");else if(qty("log")>0)craft("plank");else return false;
      }else craft(n);
      return true;
   }
   stop("Diamond set complete");return true;
 }
 boolean supplies(){
    if(hell())return soloNether();
    if(qty("diamond_pickaxe")>0&&!have("diamond_helmet")&&qty("diamond")>=5&&(hasTable()||qty("plank")+4*qty("log")>=4||qty("crafting_table")>0)){craft("diamond_helmet");return true;}
    if(gear())return true;
    if(qty("diamond_pickaxe")>0&&have("diamond_helmet")){
        if(qty("log")>0&&qty("plank")<6){craft("plank");return true;}
        if(qty("stick")<4&&qty("plank")>=2){craft("stick");return true;}
        if(tools("iron_pickaxe")<50&&qty("raw_iron")>=3&&qty("cobble")>=8&&qty("plank")>=2&&tools("diamond_pickaxe")<=240){smelt();return true;}
        if(qty("iron_ingot")>=3&&tools("iron_pickaxe")<50&&qty("stick")>=2){craft("iron_pickaxe");return true;}
        if((tools("stone_pickaxe")<5||tools("stone_pickaxe")<300&&hasTable())&&(hasTable()||qty("plank")>=4||qty("log")>0)&&qty("stick")>=2&&qty("cobble")>=4&&emptyCount()>6){craft("stone_pickaxe");return true;}
        if(tools("stone_pickaxe")<6&&tools("iron_pickaxe")<25&&tools("diamond_pickaxe")<=155){stop("Tools low");return true;}
        return false;
    }
    if(qty("diamond")>=3&&qty("diamond_pickaxe")==0&&(table!=null||qty("plank")+4*qty("log")>=6)){
       if(qty("stick")<2){if(qty("plank")>=2)craft("stick");else if(qty("log")>0)craft("plank");else stop("Need sticks");return true;}
       if(!hasTable()&&table!=null&&qty("plank")+4*qty("log")<4&&qty("crafting_table")==0)return toWorkshop(table,true);
       craft("diamond_pickaxe");return true;
    }
    if(hasTable()&&qty("diamond_pickaxe")>=1){
       if(qty("diamond")>=5&&!have("diamond_helmet")){craft("diamond_helmet");return true;}
       if(qty("diamond")>=4&&!have("diamond_boots")){craft("diamond_boots");return true;}
    }
    if(tools("diamond_pickaxe")>120)return false;
    if(resumeTunnel!=null&&tools("stone_pickaxe")>100&&qty("stick")<2){
        if(!here.equals(resumeTunnel))return toWorkshop(resumeTunnel,false);
        log("Resumed after workbench");resumeTunnel=null;
    }
    if(tools("stone_pickaxe")<=10&&tools("iron_pickaxe")>0&&qty("plank")>=2&&qty("stick")<2){craft("stick");return true;}
    if(tools("stone_pickaxe")<=10&&qty("stick")>=2&&qty("plank")<4&&table!=null&&!hasTable()&&tools("iron_pickaxe")>0){
        if(resumeTunnel==null){resumeTunnel=here;log("Return to workbench for tools");}
        return toWorkshop(table,true);
    }
    if(resumeTunnel!=null&&hasTable()&&qty("stick")>=2&&emptyCount()>1&&tools("stone_pickaxe")<250){
       craft("stone_pickaxe");return true;
    }
    if(resumeTunnel!=null&&tools("stone_pickaxe")>100&&emptyCount()<=1){if(!here.equals(resumeTunnel))return toWorkshop(resumeTunnel,false);resumeTunnel=null;}

    if(qty("plank")<6&&qty("log")>0){craft("plank");return true;}
    if(qty("torch")==0&&qty("coal")>0&&qty("stick")>=3){craft("torch");return true;}
    if(qty("stick")<4&&qty("plank")>=2&&(qty("plank")>=6||hasTable()&&tools("iron_pickaxe")>0&&qty("stick")<2&&tools("stone_pickaxe")<280)){craft("stick");return true;}
    if((tools("stone_pickaxe")<8||hasTable()&&tools("stone_pickaxe")<350&&qty("stick")>=(tools("iron_pickaxe")>0?2:4)&&qty("cobble")>=11&&emptyCount()>2)&&qty("cobble")>=3&&qty("stick")>=2){craft("stone_pickaxe");return true;}
    if(tools("iron_pickaxe")==0){
       if(qty("iron_ingot")>=3){craft("iron_pickaxe");return true;}
       if(qty("raw_iron")+qty("iron_ingot")>=3&&(qty("cobble")>=8||qty("furnace")>0||hasStove())){smelt();return true;}
    }
    return false;
 }

 boolean looksLikeTree(BlockPos t){
    if(!matches(at(t),"log"))return false;
    for(int i=1;i<10;i++){
        var b=t.above(i);String n=at(b);
        if(n.endsWith("_leaves"))return true;
        if(!matches(n,"log"))break;
        for(Direction d:DIR)if(at(b.relative(d)).endsWith("_leaves"))return true;
    }
    for(int i=0;i<5;i++){
       String n=at(t.below(i+1));
       if(Set.of("dirt","grass_block","podzol","rooted_dirt","coarse_dirt","mud","moss_block").contains(n))return true;
       if(!matches(n,"log"))break;
    }
    return false;
 }
 boolean needDrop(String n){
    return matches(n,"log")||n.equals("diamond")||n.equals("ancient_debris")||n.equals("raw_iron")||n.equals("iron_ingot")||n.equals("apple")||
      n.equals("stick")||n.equals("crafting_table")||n.equals("furnace");
 }
 boolean reclaim(){
    ItemEntity goal=null;double dist=225;
    for(var ent:w.entitiesForRendering())if(ent instanceof ItemEntity item){
       String type=name(item.getItem());
       if(!type.equals("diamond")&&!type.equals("ancient_debris")&&!(type.equals("raw_iron")&&qty("raw_iron")+qty("iron_ingot")<3&&tools("iron_pickaxe")==0))continue;
       double d=item.distanceToSqr(p);if(d>=dist)continue;
       dist=d;goal=item;
    }
    if(goal==null)return false;
    if(ticks%20==1)log("Recover "+name(goal.getItem())+" "+id(goal.blockPosition())+" distance "+dist);
    if(goal.tickCount<11){rest();return true;}
    var a=goal.blockPosition();
    if(here.equals(a)){if(goal.tickCount<20){rest();return true;}return false;}
    Map<BlockPos,BlockPos> par=new HashMap<>();par.put(here,here);
    ArrayDeque<BlockPos> q=new ArrayDeque<>();q.add(here);BlockPos best=null;
    double score=here.distSqr(a);
    while(!q.isEmpty()&&par.size()<1100){
       var b=q.remove();if(b.equals(a))break;
       for(var dir:DIR)for(int dy:new int[]{0,-1,1}){
          var c=b.relative(dir).above(dy);
          if(par.containsKey(c)||!walkable(c)||dy>0&&!clear(b.above(2))||dy<0&&!clear(c.above(2)))continue;
          if(c.distSqr(here)>225)continue;
          par.put(c,b);q.add(c);
          if(c.distSqr(a)<score){score=c.distSqr(a);best=c;}
       }
    }
    if(best!=null){
       while(!par.get(best).equals(here))best=par.get(best);
       go(best);return true;
    }
    if(goal.tickCount<22){rest();return true;}
    if(Set.of("diamond","ancient_debris").contains(name(goal.getItem()))){
       for(var d:DIR){
          var b=here.relative(d);if(b.distSqr(a)>=here.distSqr(a))continue;
          for(var t:List.of(b.above(),b))if(!clear(t)&&canRemove(t)&&!t.equals(table)&&!t.equals(stove)){dig(t);return true;}
          if(a.getY()<here.getY()&&clear(b)&&clear(b.above())&&floor(b.below(2))&&canRemove(b.below())){dig(b.below());return true;}
       }
    }
    if(here.distManhattan(a)<=2){
      if(a.getY()<here.getY()&&a.distManhattan(here)==2&&!clear(a.above(2))&&canRemove(a.above(2))){dig(a.above(2));return true;}
      return false;
    }
    stop("Drop unreachable "+id(a));return true;
 }
 boolean pickup(){
    for(var ent:w.entitiesForRendering()){
       if(!(ent instanceof ItemEntity item)||ent.distanceToSqr(p)>10||!needDrop(name(item.getItem())))continue;
       var a=item.blockPosition();if(!walkable(a)||Math.abs(a.getY()-here.getY())>1){
         if(phase>0&&item.tickCount>6&&here.distManhattan(a)<=2&&Math.abs(a.getX()-here.getX())+Math.abs(a.getZ()-here.getZ())==1){
            var b=new BlockPos(a.getX(),here.getY(),a.getZ());
            for(var t:List.of(b.above(),b))if(!clear(t)&&canRemove(t)&&!t.equals(table)&&!t.equals(stove)&&!at(t).endsWith("_ore")){dig(t);return true;}
         }
         continue;
       }
       if(a.equals(here)){if(item.tickCount<15){rest();return true;}continue;}
       if(here.distManhattan(a)<=2&&Math.abs(a.getX()-here.getX())+Math.abs(a.getZ()-here.getZ())==1){
          if(a.getY()>here.getY()&&!clear(here.above(2))||a.getY()<here.getY()&&!clear(a.above(2)))continue;
          go(a);return true;
       }
    }
    return false;
 }
 void trees(){
    state="Gather wood "+qty("log")+" logs";
    if(qty("log")*4+qty("plank")>=36){phase=1;move=null;heading=Direction.fromYRot(p.getYRot());save();return;}
    BlockPos drop=null;double nearestDrop=81;
    for(var e:w.entitiesForRendering())if(e instanceof ItemEntity it&&matches(name(it.getItem()),"log")&&it.distanceToSqr(p)<nearestDrop&&walkable(it.blockPosition())&&!rejected.contains(it.blockPosition())){
        drop=it.blockPosition();nearestDrop=it.distanceToSqr(p);
    }
    if(drop==null)for(int y:new int[]{1,0,2,3,4,5,-1})for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
       BlockPos a=here.offset(x,y,z);
       if(!matches(at(a),"log")||a.equals(here.below())||sight(a)==null)continue;
       if(!knownTrees.contains(a)&&!looksLikeTree(a))continue;
       for(int j=-3;j<=6;j++)if(matches(at(a.above(j)),"log"))knownTrees.add(a.above(j));
       if(y==-1&&!floor(a.below()))continue;
       dig(a);return;
    }
    if(!p.onGround()){rest();return;}
    BlockPos tree=null;double nearest=Double.MAX_VALUE;
    for(int dx=-14;dx<=14;dx++)for(int dz=-14;dz<=14;dz++)for(int dy=-2;dy<=5;dy++){
        BlockPos a=here.offset(dx,dy,dz);if(!matches(at(a),"log")||rejected.contains(a)||!looksLikeTree(a))continue;
        double val=dist(a);if(val>=nearest)continue;
        var h=ray(Vec3.atCenterOf(a));
        if(!h.getBlockPos().equals(a)&&!at(h.getBlockPos()).endsWith("_leaves")&&!matches(at(h.getBlockPos()),"log"))continue;
        nearest=val;tree=a;
    }
    if(drop!=null)tree=drop;
    // Local path search, VPT's preferred heading breaks equal-cost route choices.
    Map<BlockPos,BlockPos> parent=new HashMap<>();Map<BlockPos,Integer> cost=new HashMap<>();
    ArrayDeque<BlockPos> q=new ArrayDeque<>();parent.put(here,here);cost.put(here,0);q.add(here);
    BlockPos best=null;double score=Double.MAX_VALUE;
    double h=Math.toRadians(p.getYRot()+Expedition.yaw);
    double f=((Expedition.keys&2)>0?-1:1),r=((Expedition.keys&8)>0?1:0)-((Expedition.keys&4)>0?1:0);
    double vx=-Math.sin(h)*f-Math.cos(h)*r,vz=Math.cos(h)*f-Math.sin(h)*r;
    while(!q.isEmpty()&&parent.size()<430){
        var a=q.remove();int c=cost.get(a);if(c>12)continue;
        for(var d:DIR)for(int dy:new int[]{0,-1,1}){
           var b=a.relative(d).above(dy);
           if(parent.containsKey(b)||!walkable(b)||dy>0&&!clear(a.above(2))||dy<0&&!clear(b.above(2)))continue;
           if(at(b.below()).endsWith("_leaves")&&dy>0)continue;
           parent.put(b,a);cost.put(b,c+1);q.add(b);
           double dx=b.getX()-here.getX(),dz=b.getZ()-here.getZ(),dot=dx*vx+dz*vz;
           double s=(tree!=null?Math.sqrt(b.distSqr(tree))+.21*c-.025*dot:-dot-.5*c)+seen.getOrDefault(b,0)*2;
           if(s<score){best=b;score=s;}break;
        }
    }
    if(drop!=null){
       if(parent.containsKey(drop)&&!drop.equals(here))best=drop;
       else {rejected.add(drop);rest();return;}
    }
    if(best==null){stop("No path to wood");return;}
    while(!parent.get(best).equals(here))best=parent.get(best);
    if(seen.getOrDefault(best,0)>4){if(tree!=null)rejected.add(tree);if(qty("log")>=8){phase=1;move=null;save();return;}if(blocked++>10){stop("Wood path blocked");return;}seen.clear();rest();return;}
    if(moved%12==0)log("Wood search logs="+qty("log")+" target="+(tree!=null)+" VPT="+Expedition.keys);
    go(best);
 }
 boolean canRemove(BlockPos a){
    if(a.equals(here.below())||!natural(a)||danger(a)||sight(a)==null)return false;
    for(Direction d:Direction.values())if(d!=DOWN&&danger(a.relative(d)))return false;
    return !(bs(a.above()).getBlock() instanceof FallingBlock&&a.getY()>=here.getY()+1);
 }
 boolean ore(){
    BlockPos best=null;int value=0;boolean iron=tools("iron_pickaxe")>0||tools("diamond_pickaxe")>0;
    for(int y=-3;y<=5;y++)for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
       BlockPos a=here.offset(dx,y,dz);String n=at(a);
       if(hell()){if(n.equals("ancient_debris")&&canRemove(a)){dig(a);return true;}continue;}
       if(!n.endsWith("_ore"))continue;
       if(!n.contains("diamond")&&!n.contains("iron")&&!n.contains("coal"))continue;
       if(!canRemove(a)||a.equals(here.below()))continue;
       int score=0;
       if(n.contains("diamond")&&iron)score=100;
       else if(n.contains("iron")&&!iron&&qty("raw_iron")+qty("iron_ingot")<3)score=30;
       else if(n.contains("coal")&&!iron&&qty("coal")<1&&y>=0)score=12;
       if(score>value){best=a;value=score;}
    }
    if(best==null)return false;
    dig(best);return true;
 }
 boolean pathAllowed(BlockPos dest,boolean down){
    if(!w.isLoaded(dest)||!floor(dest.below())||danger(dest)||danger(dest.above()))return false;
    if(down&&danger(dest.above(2)))return false;
    for(int dy=0;dy<=(down?2:1);dy++){
        var t=dest.above(dy);
        if(!air(t)&&!natural(t))return false;
        if(t.equals(table)||t.equals(stove))return false;
        for(var side:Direction.values())if(side!=DOWN&&danger(t.relative(side)))return false;
    }
    if(bs(dest.above(down?3:2)).getBlock() instanceof FallingBlock)return false;
    return true;
 }
 int litAt=-1234;
 boolean light(){
    if(qty("torch")<1||moved-litAt<17||here.getY()>70||tools("stone_pickaxe")<20||hasTable()||hasStove())return false;
    var a=here.relative(heading.getOpposite());
    if(air(a.below()))return false;
    if(floor(a))a=a.above();
    if(!air(a)||!floor(a.below())||at(a.below()).equals("crafting_table")||at(a.below()).equals("furnace")||!canSee(a.below(),Vec3.atCenterOf(a.below()).add(0,.495,0)))return false;
    if(!equip("torch"))return true;
    use(a.below(),true);if(await>0){litAt=moved;placements=0;}return true;
 }
 boolean prospect(){
    if((hell()?here.getY()>16:here.getY()>-57)||moved%3!=0||tools("iron_pickaxe")==0||!p.onGround())return false;
    for(var side:new Direction[]{heading.getClockWise(),heading.getCounterClockWise()}){
       for(int k=1;k<=4;k++){
          var a=here.above().relative(side,k);
          if(air(a))continue;
          if(!canRemove(a)||a.equals(table)||a.equals(stove)||danger(a.below())||at(a).contains("redstone_ore")||at(a).contains("gold_ore")||at(a).contains("lapis_ore"))break;
          dig(a);return true;
       }
    }
    return false;
 }
 void tunnel(){
    if(supplies())return;
    if(ore())return;
    if(light())return;
    if(prospect())return;
    if(!p.onGround()){rest();return;}
    if(here.getY()<-57&&heading!=null){
       var a=here.relative(heading).above();
       if(walkable(a)&&clear(here.above(2))){go(a);return;}
    }
    boolean iron=tools("iron_pickaxe")>0||tools("diamond_pickaxe")>0;
    int y=here.getY();
    boolean down=hell()?y>15:y>(iron?-57:16);
    if(!hell()&&!iron&&y<=20&&y>=13)down=false;
    if(y<=-58)down=false;
    if(!iron&&y<13)down=false;
    if(ticks%15==0&&p.getFoodData().getFoodLevel()<7){stop("Food low");return;}
    Direction pick=null;BlockPos dest=null;
    double best=1e6;
    for(var d:new Direction[]{heading,heading.getClockWise(),heading.getCounterClockWise(),heading.getOpposite()}){
       for(boolean descend:down?new boolean[]{true,false}:new boolean[]{false}){
         var a=here.relative(d).below(descend?1:0);
         if(!pathAllowed(a,descend)||rejected.contains(a))continue;
         double score=(descend==down?0:10)+(d==heading?0:d==heading.getOpposite()?9:3);
         score+=seen.getOrDefault(a,0)*30;
         if(air(a)&&air(a.above()))score+=phase>=2?2:-1;
         if(descend&&!air(a)&&!air(a.above())&&bs(a.above(3)).getBlock() instanceof FallingBlock)continue;
         double policyAngle=Math.toRadians(p.getYRot()+Expedition.yaw);
         double forward=(Expedition.keys&1)!=0?1:(Expedition.keys&2)!=0?-1:0;
         score-=.3*forward*(-d.getStepX()*Math.sin(policyAngle)+d.getStepZ()*Math.cos(policyAngle));
         if(score<best){best=score;pick=d;dest=a;}
       }
    }
    if(dest==null||best>80){stop("Replan around obstruction");return;}
    heading=pick;
    for(int dy=here.getY()+1-dest.getY();dy>=0;dy--){
       var a=dest.above(dy);if(air(a))continue;
       if(!natural(a)||sight(a)==null){if(clear(a))continue;rejected.add(dest);rest();return;}
       if((at(a).contains("gold_ore")||at(a).contains("redstone_ore")||at(a).contains("diamond_ore")||at(a).contains("emerald_ore"))&&!iron){rejected.add(dest);rest();return;}
       dig(a);return;
    }
    if(walkable(dest)){
       phase=2;go(dest);
    }else{rest();rejected.add(dest);}
 }
 public String step(Minecraft mc,long now){
    ticks++;time=now;here=p.blockPosition();
    if(ticks%40==1){snapshot();save();}
    if(now>nextLog){
        nextLog=now+10000;
        log(state+" Y="+here.getY()+" dp="+tools("diamond_pickaxe")+" gems="+qty("diamond")+" hp="+p.getHealth()+" food="+p.getFoodData().getFoodLevel()+" logs="+qty("log")+" raw="+qty("raw_iron")+" ingots="+qty("iron_ingot")+" picks="+tools("stone_pickaxe")+"/"+tools("iron_pickaxe")+" mined="+mined+" steps="+moved);
    }
    if(now-lastStep>95000&&lastStep>0&&making.isEmpty()&&now-lastCraft>95000)stop("No progress");
    if(!reason.isEmpty())return "STOP "+reason;
    if(await>0){await--;return state;}
    if(state.equals("Restoring materials")&&m.gui.screen()!=null){resetGrid();return state;}
    if(!making.isEmpty()){gui();return state;}
    if(selling){sale();return state;}
    if(m.gui.screen() instanceof CraftingScreen&&ticks<55&&hasTable()&&emptyCount()>=4){resetGrid();return state;}
    if(m.gui.screen()!=null)return "STOP Menu open";
    
    if(p.getHealth()<17||p.isOnFire()||p.isInWater()||p.isInLava())return "STOP Safety";
    if(inv.getFreeSlot()<0){if(sale())return state;return "STOP Inventory full";}
    if(move!=null){go(move);return state;}
    if(mine!=null&&!air(mine)&&lastScene.equals(at(mine))){dig(mine);return state;}
    if(mine!=null){stall=0;mined++; if(lastScene.endsWith("_ore")||matches(lastScene,"log")||mined%20==0)log("Broke "+lastScene+" Y="+mine.getY()+" total="+mined);
       stopDig();await=2;lastStep=time;return state;}
    if(p.onGround()&&!floor(here.below())&&walkable(here.below())){go(here.below());return state;}
    if(phase>0&&reclaim())return "Recover drops";
    if(pickup())return "Collect";
    if(wear()||sale())return state;
    if(phase==0)trees();else tunnel();
    return state;
 }
}
