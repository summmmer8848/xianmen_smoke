package cn.xianmen.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

@Mod(value="xianmen",dist=Dist.CLIENT)
public final class InkClient {
    static final ResourceLocation SCROLL=ResourceLocation.fromNamespaceAndPath("xianmen","textures/gui/scroll.png");
    private static InkClient current;
    private int lastKeys=-1, mountTicks;

    private void ride(MovementInputUpdateEvent e){
        var player=e.getEntity();
        if(!(player.getVehicle() instanceof Linghe bird)){
            lastKeys=-1;
            mountTicks=0;
            return;
        }
        var input=e.getInput();
        int keys=(input.up?Linghe.FORWARD:0)|(input.down?Linghe.BACK:0)
            |(input.left?Linghe.LEFT:0)|(input.right?Linghe.RIGHT:0)
            |(input.jumping?Linghe.UP:0)|(input.shiftKeyDown?Linghe.DOWN:0);
        input.shiftKeyDown=false;
        input.jumping=false;
        if(keys!=lastKeys||mountTicks%5==0)PacketDistributor.sendToServer(new CraneInput(keys));
        lastKeys=keys;
        if(++mountTicks>5){
            float turn=net.minecraft.util.Mth.wrapDegrees(bird.getYRot()-bird.yRotO);
            player.setYRot(player.getYRot()+turn);
        }
    }
    private final java.util.Map<net.minecraft.core.BlockPos,String> boards=new java.util.HashMap<>();
    private final java.util.Map<net.minecraft.core.BlockPos, AtlasLandscape.Hall> halls = new java.util.HashMap<>();

    public static void inscribe(String title){
        if(current==null)return;
        current.draft=title;
        Minecraft.getInstance().setScreen(current.new Naming(true));
    }
    static java.util.List<AtlasLandscape.Hall> halls() {
        if (current == null || Minecraft.getInstance().level.dimension() != net.minecraft.world.level.Level.OVERWORLD)
            return java.util.List.of();
        return java.util.List.copyOf(current.halls.values());
    }
    private void boards(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||boards.isEmpty())return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=net.minecraft.world.level.Level.OVERWORLD)return;
        var eye=event.getCamera().getPosition();
        var pose=event.getPoseStack();var source=mc.renderBuffers().bufferSource();
        boolean drawn=false;
        for(var entry:boards.entrySet()){
            var q=entry.getKey();String title=entry.getValue();
            if(eye.z<q.getZ()+1||!q.closerToCenterThan(eye,112)||!mc.level.hasChunkAt(q))continue;
            var block=mc.level.getBlockState(q);
            if(!block.is(net.minecraft.world.level.block.Blocks.DARK_OAK_PLANKS)
                &&!block.is(net.minecraft.world.level.block.Blocks.DARK_PRISMARINE))continue;
            Component caption=Brush.title(title);
            float scale=Math.min(.144f,6.65f/Math.max(1,mc.font.width(caption)));
            pose.pushPose();pose.translate(q.getX()+.5-eye.x,q.getY()+.5-eye.y,q.getZ()+1.025-eye.z);
            if(!Calligraphy.draw(q,title,pose,source)){
            pose.scale(scale,-scale,scale);
            float x=-mc.font.width(caption)/2f;
            mc.font.drawInBatch(caption,x,-4,0xffffd379,true,pose.last().pose(),source,
                net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,0xf000f0);
            }
            pose.popPose();drawn=true;
        }
        if(drawn)source.endBatch();
    }
    private String name="",task="",draft="";
    private boolean pending,ceremony;
    private int timeout;
    static final net.minecraft.client.KeyMapping QUEST=new net.minecraft.client.KeyMapping("key.xianmen.quest",72,"key.categories.xianmen");
    static final net.minecraft.client.KeyMapping MAP=new net.minecraft.client.KeyMapping("key.xianmen.map",org.lwjgl.glfw.GLFW.GLFW_KEY_M,"key.categories.xianmen");
    private final InkMap map=new InkMap();
    public InkClient(net.neoforged.bus.api.IEventBus mod){
        mod.addListener((EntityRenderersEvent.RegisterRenderers e)->{
            e.registerEntityRenderer(Linghe.TYPE.get(),LingheRenderer::new);
            e.registerEntityRenderer(cn.xianmen.cultivation.JiaolongBoss.TYPE.get(),cn.xianmen.cultivation.JiaolongBossRenderer::new);
        });
        mod.addListener((RegisterKeyMappingsEvent e)->{e.register(QUEST);e.register(MAP);});
        current=this;Wire.receive=this::update;
        AtlasChart.receive=map::chart;
        mod.addListener(AtlasTable::register);
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(ValleyLoading::draw);bus.addListener(this::hud);bus.addListener(this::boards);
        bus.addListener(Hud::layer);
        bus.addListener(this::tick);
        bus.addListener((MovementInputUpdateEvent event) -> map.steer(event));
        bus.addListener(this::ride);
        bus.addListener(this::quit);
    }
    private void quit(ClientPlayerNetworkEvent.LoggingOut e){
        map.clear();boards.clear();halls.clear();Calligraphy.clear();Hud.reset();task=name=draft=""; pending=ceremony=false; timeout=0;
    }
    private void update(String data){
        Minecraft mc=Minecraft.getInstance();
        if(data.startsWith("BOARD|")){
            String[] fields = data.split("[|]", 4);
            var pos = net.minecraft.core.BlockPos.of(Long.parseLong(fields[1]));
            boards.put(pos, fields[2]);
            int radius = fields.length == 4 ? Integer.parseInt(fields[3]) : Register.RADIUS;
            halls.put(pos, new AtlasLandscape.Hall(pos.getX(), pos.getZ() - 8, radius, fields[2]));
            return;
        }
        if(data.startsWith("INSCRIBE|")){inscribe(data.substring(9));return;}
        if(data.startsWith("TASK")){Hud.flags=Integer.parseInt(data.substring(4));return;}
        if(data.equals("RITE")){ceremony=true;return;}
        if(data.equals("ERROR")){
            if(mc.screen instanceof Naming n) n.error="请用一至十二个汉字、字母或数字";
            return;
        }
        String[] parts=data.split("[|]",3);
        if(parts.length!=3) return;
        name=parts[1]; task=parts[2];
        pending=parts[0].equals("NAME");
        timeout=parts[0].equals("COMPLETE")?140:-1;
        if(!pending && mc.screen instanceof Naming) mc.setScreen(null);
    }
    private void tick(ClientTickEvent.Post e){
        map.tick(Minecraft.getInstance());
        if(timeout>0) timeout--;
        while(MAP.consumeClick()){
            var client=Minecraft.getInstance();
            if(client.screen==null&&client.player!=null&&!pending)client.setScreen(map.new Atlas());
        }
        while(QUEST.consumeClick()){
            var client=Minecraft.getInstance();
            if(client.screen==null&&client.player!=null&&!pending)client.setScreen(new QuestScroll(()->task));
        }
        if(!pending||cn.xianmen.cultivation.Folio.awaitingChoices()) return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.screen==null && mc.player!=null && mc.level!=null){
            pending=false;
            if(ceremony){
                ceremony=false;
                mc.setScreen(new Rite(()->{if(name.isEmpty())mc.setScreen(new Naming());else mc.setScreen(null);}));
            }else mc.setScreen(new Naming());
        }
    }
    private void hud(RenderGuiEvent.Post e){
        Minecraft mc=Minecraft.getInstance();
        if(!mc.options.hideGui&&mc.player!=null&&!mc.player.isSpectator()&&(mc.screen==null||cn.xianmen.cultivation.Folio.wheeling()))Hud.render(e.getGuiGraphics(),mc,task);
        if(!mc.options.hideGui&&(mc.screen==null||cn.xianmen.cultivation.Folio.wheeling()))map.drawMini(e.getGuiGraphics());
    }
    private final class Naming extends Screen {
        private EditBox field;
        private int x,y;
        private String error="";
        final boolean edit;
        Naming(){this(false);}
        Naming(boolean edit){super(Component.literal(edit?"宗门题匾":"掌门接印"));this.edit=edit;}
        @Override protected void init(){
            x=(width-292)/2;
            y=(height-188)/2;
            field=new EditBox(font,x+83,y+109,128,14,Component.literal("宗门名"));
            field.setMaxLength(24);
            field.setBordered(false);
            field.setTextColor(0xff243e39);
            field.setValue(draft);
            field.setResponder(s->{draft=s;error="";});
            addRenderableWidget(field);
            setInitialFocus(field);
        }
        private void center(GuiGraphics g,String s,int dy,int color){
            g.drawString(font,s,x+146-font.width(s)/2,y+dy,color,false);
        }
        @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){}
        @Override public void render(GuiGraphics g,int mx,int my,float partial){
            Brush.lake(g,width,height);
            Brush.art(g,"seal",x+77,y+23,16,16);
            Brush.ink(g,font,Brush.title(edit?"宗  门  题  匾":"掌  门  接  印"),x+146,y+27,0xff813925,1.2f,1);
            center(g,edit?"大殿与宗门簿同步更名。":"你在旧殿醒来，掌中玉印尚温。",50,0xff1d3733);
            center(g,edit?"一至十二字，回车落款，Esc 取消。":"过荷池循石路，西有灵田，东有弟子舍。",65,0xff45554b);
            Brush.ink(g,font,Brush.subtitle("为你的宗门取名"),x+146,y+88,0xff47382c,1,1);
            g.fill(x+77,y+103,x+215,y+122,0xcffffdf3);
            g.fill(x+77,y+121,x+215,y+122,0xff256456);
            center(g,error,126,0xffa32b1c);
            int red=hover(mx,my)?0xffb4422b:0xff942f20;
            g.fill(x+115,y+141,x+177,y+162,red);
            center(g,"落  款",148,0xfffff4cf);
            super.render(g,mx,my,partial);
        }
        private boolean hover(double mx,double my){
            return mx>=x+115 && mx<x+177 && my>=y+141 && my<y+162;
        }
        private boolean accept(){
            if(!new Household().accept(draft)) error="请用一至十二个汉字、字母或数字";
            else PacketDistributor.sendToServer(new Wire(edit?"EDIT|"+draft:draft));
            return true;
        }
        @Override public boolean mouseClicked(double mx,double my,int button){
            return button==0 && hover(mx,my)?accept():super.mouseClicked(mx,my,button);
        }
        @Override public boolean keyPressed(int key,int scan,int mods){
            if(key==257||key==335) return accept();
            return super.keyPressed(key,scan,mods);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
}

