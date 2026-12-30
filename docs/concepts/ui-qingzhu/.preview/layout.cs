using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;
public class Paint {
 string root,dest;
 const int A=86,R=1288,H=546;
 const string S="MiSans",F="FZYaSong-M-GBK",W="FFFFFF",V="A13726",T="126150",G="946027",D="1E312F",P="FFFBF1",L="F6F2E7",M="465654",sep="4E907F60",old="docs/concepts/ui-dengzhu/",atlas="src/main/resources/assets/xianmen/textures/gui/atlas/";
 static string[] a(string t){return t.Split(' ');}
 DrawingVisual v;DrawingContext d;
 Dictionary<string,BitmapImage> images=new Dictionary<string,BitmapImage>();
 Dictionary<string,Brush> br=new Dictionary<string,Brush>();
 Dictionary<string,Color> cols=new Dictionary<string,Color>();
 Color c(string co){if(!cols.ContainsKey(co))cols[co]=(Color)ColorConverter.ConvertFromString("#"+co);return cols[co];}
 Brush b(string co){if(co==null)return null;if(!br.ContainsKey(co)){var q=new SolidColorBrush(c(co));q.Freeze();br[co]=q;}return br[co];}
 Pen pen(string co,double t=1){return co==null?null:new Pen(b(co),t){StartLineCap=PenLineCap.Round,EndLineCap=PenLineCap.Round,LineJoin=PenLineJoin.Round};}
 void box(double x,double y,double w,double h,string co,double r=0,string edge=null,double t=1){d.DrawRoundedRectangle(b(co),pen(edge,t),new Rect(x,y,w,h),r,r);}
 LinearGradientBrush grad(string a,string e,double ang=0){return new LinearGradientBrush(c(a),c(e),ang);}
 void fade(double x,double y,double w,double h,string f,string t,double ang=0){d.DrawRectangle(grad(f,t,ang),null,new Rect(x,y,w,h));}
 void glow(double x,double y,double rx,double ry,string co){d.DrawEllipse(new RadialGradientBrush(c(co),c("00"+co.Substring(co.Length-6))),null,new Point(x,y),rx,ry);}
 void oval(double x,double y,double rx,double ry,string co,string edge=null,double t=1){d.DrawEllipse(b(co),pen(edge,t),new Point(x,y),rx,ry);}
 void dot(double x,double y,double r,string co,string edge=null,double t=1){oval(x,y,r,r,co,edge,t);}
 void line(double x,double y,double u,double j,string co,double w=1){d.DrawLine(pen(co,w),new Point(x,y),new Point(u,j));}
 void path(string g,string fill=null,string stroke=null,double w=1.3){d.DrawGeometry(b(fill),pen(stroke,w),Geometry.Parse(g));}
 void gp(string g,string f,string t,double deg=90,string e=null,double w=1.2){d.DrawGeometry(grad(f,t,deg),pen(e,w),Geometry.Parse(g));}
 void mv(double x,double y,double s=1,double angle=0,double rev=1){var mat=Matrix.Identity;mat.Scale(s*rev,s);mat.Rotate(angle);mat.Translate(x,y);d.PushTransform(new MatrixTransform(mat));}
 void pop(){d.Pop();}
 void mask(double begin=.1,double end=.9,double ang=0){d.PushOpacityMask(new LinearGradientBrush(new GradientStopCollection(){new GradientStop(Colors.Transparent,0),new GradientStop(Colors.Black,begin),new GradientStop(Colors.Black,end),new GradientStop(Colors.Transparent,1)},ang));}
 void txt(string str,double x,double y,double z=20,string co=D,string family=S,int align=0,double max=0){
 var t=new FormattedText(str,CultureInfo.GetCultureInfo("zh-CN"),FlowDirection.LeftToRight,new Typeface(family),z,b(co));
 double xx=x-align*.5*t.Width;if(xx<0||xx+t.Width>1920.5||y<z*.5||y+z*.5>1080||max>0&&t.Width>max)throw new Exception(str+" x "+xx+" y "+y+" width "+t.Width);d.DrawText(t,new Point(xx,y-t.Height*.5));}
 void mid(string str,double x,double y,double size=20,string col=D,string family=S,double max=0){txt(str,x,y,size,col,family,1,max);}
 void rt(string str,double x,double y,double size=20,string col=D,string family=S){txt(str,x,y,size,col,family,2);}
 BitmapImage img(string id){if(!images.ContainsKey(id)){var f=Path.Combine(root,id.Contains("/")?id:"docs/screenshots/"+id+".png");if(!File.Exists(f))throw new Exception(f);images[id]=new BitmapImage(new Uri(f));}return images[id];}
 void pic(string id,double x,double y,double w,double h,double op=1){if(op<1)d.PushOpacity(op);d.DrawImage(img(id),new Rect(x,y,w,h));if(op<1)pop();}
 void dia(double x,double y,double r,string co,string edge=null){mv(x,y,1,45);box(-r*.707,-r*.707,1.414*r,1.414*r,co,0,edge);pop();}
 void start(){v=new DrawingVisual();RenderOptions.SetBitmapScalingMode(v,BitmapScalingMode.HighQuality);d=v.RenderOpen();box(0,0,1920,1080,"F7F3E8");}
 void save(string id,int h=1080){d.Close();var r=new RenderTargetBitmap(1920,h,96,96,PixelFormats.Pbgra32);r.Render(v);
 var png=new PngBitmapEncoder();png.Frames.Add(BitmapFrame.Create(r));
 using(var stream=File.Create(Path.Combine(dest,id+".png")))png.Save(stream);Console.WriteLine(id);}
 void arrow(double x,double y,string co){line(x-10,y,x+10,y,co,1.45);line(x+10,y,x+4,y-5,co,1.45);line(x+10,y,x+4,y+5,co,1.45);}
 void seal(double x,double y,double z=1){
 mv(x,y,z,-3);path("M-17,-18 L15,-18 L18,-15 L17,16 L14,17 L-17,17Z",V);path("M-12,4 L-6,-6 L-1,1 L4,-10 L13,5 M-9,6 L-6,2 L-1,8 L4,-3 L9,6 M-11,11 H12",null,P,1.55);dot(-10,-10,2,P);pop();}
 void btn(double x,double y,string name,double w=192){
 box(x,y-26,w,52,"AD3927",3);fade(x+3,y-25,w-6,2,"33FFDC86","00F9E3BD");
 mid(name,x+w*.485-8,y-1,21,P,F);arrow(x+w-31,y,"F9DCB3");}
 void bar(double x,double y,double w,double q,string co,double h=4.4){
 box(x,y-h/2,w,h,"33808773",1);if(q>0){box(x,y-h/2,w*q,h,co,1);dot(x+w*q,y,h/2+1.25,co);}}
 void bamboo(double x,double y,double s,double angle,string color){
 mv(x,y,s,angle);path("M-40,-8 Q116,3 268,83 M142,37 Q223,17 311,34 M85,20 Q132,94 175,125 M156,41 Q224,107 279,119 M50,9 Q100,-15 196,-17",null,color,2.4);
 path("M-10,-6 Q106,-3 254,75 Q83,-1 -10,2Z",color);
 double[] xx={59,94,158,194,257,265,304,208,134,174,279,240,112},yy={13,26,41,55,76,29,33,91,82,125,119,27,-10},rr={62,95,-39,-26,51,-15,22,70,40,64,36,-62,-18};
 for(int i=0;i<xx.Length;i++){mv(xx[i],yy[i],.78+(i%5)*.092,rr[i]);
 path("M0,0 Q39,-6 99,25 Q61,20 46,16 Q19,10 0,0Z",color);
 if(i%3!=0)path("M0,0 Q26,-10 81,-25 Q37,-3 0,0Z",color);
 if(i%3==1)path("M7,3 Q30,19 48,69 Q21,49 7,3Z",color);pop();}pop();}
 void paper(){
 fade(0,0,1920,1080,"FAF7ED","E6F1EC",87);glow(978,340,1200,766,"F4FFFDF3");
 glow(-20,1100,651,466,"7086B5A5");glow(1960,44,535,653,"52A9CCBE");}
 void leaves(){
 bamboo(-52,1092,.96,-65,"19235246");bamboo(-17,1126,.83,-35,"11205242");
 bamboo(1927,-85,1.09,94,"161A493F");bamboo(2023,-40,.88,125,"16164C41");}


void bird(double x,double y,double s,double angle){
 mv(x,y,s,angle);
 path("M-21,-5 C-8,-6 -6,-4 0,0 Q6,-7 18,-9 Q8,-5 1,4 Q-7,-2 -21,-5Z","B33C5651");pop();}
void lake(){
 glow(955,425,647,510,"38FCDA8B");
 glow(862,336,241,215,"48FFC595");
 d.PushClip(new EllipseGeometry(new Point(828,312),70,70));
 fade(755,238,150,150,"DEEC9767","0AF8C589",90);pop();
 bird(735,308,.78,-13);bird(762,271,.48,6);bird(739,255,.39,-12);
 mask(.38,.64);mask(.31,.73,90);pic(atlas+"mist.png",0,214,1920,821,.235);pop();pop();
 mask(.395,.61);
 gp("M0,515 Q268,538 459,450 C553,396 607,500 698,457 Q735,428 790,465 Q862,493 945,478 Q1050,484 1130,404 Q1173,344 1227,393 Q1307,434 1398,388 Q1678,283 1999,431 V658 H0Z","30598A82","00709982");
 gp("M0,447 C278,439 380,579 529,514 C716,413 722,530 885,553 Q1020,611 1123,497 C1211,399 1270,500 1384,487 Q1505,417 1619,452 T1920,528 V678 H0Z","49538478","00568C7F");
 gp("M0,574 C373,437 456,662 630,551 C742,483 755,596 892,603 C991,631 1096,629 1159,565 Q1220,508 1291,547 C1501,665 1682,375 1920,461 V739 H0Z","56508478","0063857D");
 pop();
 glow(945,649,651,113,"ABFFFFF7");
 mask(.33,.64);mask(.5,.73,90);pic(atlas+"mist.png",210,333,1305,573,.21);pop();pop();
 glow(968,839,707,196,"6268A9A3");
 glow(1151,792,520,143,"3979A39A");
 glow(830,772,274,177,"88FFF7D5");
 var r=new Random(954);
 for(int i=0;i<122;i++){double x=648+r.NextDouble()*549,y=708+r.NextDouble()*267;double z=r.NextDouble()*74+2;
 fade(x,y,z,.55+r.NextDouble()*1.4,i%6==0?"375C8B83":"AAFFFFFD","00FFFFFF");}
}
void ripple(double x,double y,double s){
 mv(x,y,s);path("M-186,1 C-207,-20 -24,-35 124,-20 M146,-18 C258,-2 129,27 -51,24 M-74,22 Q-145,20 -164,13",null,"AFFBFFFC",1.7);
 path("M-148,-17 Q-106,-24 -23,-24 M66,22 Q151,14 167,6",null,"603C776E",1);
 pop();}
void leaf(double x,double y,double s,double angle,string col){mv(x,y,s,angle);
 path("M-24,0 C-12,-7 12,-10 24,-2 Q0,4 -24,0",col);
 path("M-14,0 Q7,-5 20,-3",null,"88F4F7D9",.9);pop();}
void person(int id){
 bool hero=id==0;
 double size=hero?.915:.942,cx=hero?967:952,feet=hero?838:828;
 const double floor=850;
 glow(960,846,270,55,"61356253");glow(960,850,140,16,"A51A3730");glow(961,852,102,5,"AC1C302B");
 ripple(969,848,1.13);ripple(967,846,.8);
 leaf(760,871,.76,-11,"997D9774");leaf(1140,825,.49,22,"AA458970");leaf(1220,891,.66,7,"864B9079");leaf(833,784,.40,7,"99688866");
 leaf(777,526,.62,31,"9347816C");leaf(1179,452,.42,-48,"A4427C6D");leaf(1185,614,.72,-25,"735F7357");
 var shapes=hero?new[]{
 "M966,228 L979,220 1037,221 1037,250 1041,255 1041,262 1055,263 1055,318 1061,318 1084,414 1114,415 1124,555 1124,562 1084,618 1081,631 1070,631 1095,769 1086,771 1057,770 1060,830 1033,837 969,834 966,784 964,785 961,831 936,838 871,835 877,764 873,763 886,623 870,625 812,589 825,411 852,403 887,405 887,392 878,391 881,316 883,315 883,276 911,259 962,260 962,254 966,251Z",
 "M946,239 L1074,242 1074,238 1089,238 1089,252 1074,252 1074,249 946,245Z",
 "M1051,264 L1110,285 1162,270 1224,290 1162,281 1127,302 1110,302 1055,279 1110,317 1151,307 1190,318 1151,317 1110,332 1051,304Z",
 "M790,612 L790,608 798,604 799,596 795,588 804,590 Q814,579 827,589 L831,593 840,594 844,590 836,590 837,582 Q852,578 853,593 Q854,600 846,604 L851,611 868,614 871,634 831,663 791,656 786,633 800,626 804,614 801,611Z",
 "M1085,603 A36,36 0 1 1 1112,630 L1103,628 1090,648 1082,648 1081,640 1094,621Z"
 }:new[]{"M869,247 L897,230 1047,233 1047,248 1043,251 1043,383 1036,387 1107,391 1111,610 1084,617 1041,615 1048,820 1021,828 954,825 950,773 949,823 935,826 868,823 877,604 859,608 787,605 809,386 836,378 873,380 873,263 869,263Z","M806,602 L824,603 844,606 856,606 Q838,625 816,622 L807,634 805,632 808,618Z"};
 mv(960-cx*size,floor-feet*size,size);
 var geo=new GeometryGroup(){FillRule=FillRule.Nonzero};
 foreach(string s in shapes)geo.Children.Add(Geometry.Parse(s));
 d.PushClip(geo);pic(old+(hero?"J":"NPC")+".png",0,0,1920,1080);pop();pop();
 }
 void top(int i){
 seal(A+17,65);txt(a("人物道途 宗门簿 山门相逢")[i],A+55,64,26,D,F);
 string[] nav=a(new[]{"属性 功法 招式 突破","山门 门人 仓库 宗务 经营 营建","详情 交易 交谈 门下"}[i]);
 for(int k=0;k<nav.Length;k++){double x=960+147*(k-(nav.Length-1)*.5);
 mid(nav[k][0]+"  "+nav[k][1],x,63,22,k==0?V:M,F);
 if(k==0){line(x-33,91,x+33,91,"BB4829",2);dia(x,91,4,V);}}
 rt("Esc",1796,63,16,M);line(1818,56,1832,70,D,1.7);line(1818,70,1832,56,D,1.7);}
 void back(int i){
 start();paper();lake();glow(300,592,512,635,"90FAF9EF");glow(1661,582,509,605,"A5F6F9EF");leaves();if(i!=1)person(i);else temple();top(i);}

 void temple(){
 glow(978,826,312,42,"6E325451");glow(932,811,346,69,"33506644");
 mv(960-.82*637,280,.82);
 var roof="M291,299 H307 V306 H330 V324 H346 V330 H363 V335 H376 V343 H390 V335 H402 V330 H416 V324 H430 V317 H442 V309 L470,302 L431,298 V292 H417 V280 H406 V262 H400 V254 H391 V244 H383 V236 H374 V209 L388,212 V218 H409 V231 H422 V238 H432 V245 H445 V251 H461 V247 H472 V244 H484 V239 H495 V233 H505 V229 H517 V226 H526 V219 H536 V209 H546 V206 H555 V201 H563 V197 H555 V191 H549 V183 H543 V167 H540 V152 H556 V164 H561 V171 H567 V181 H572 V185 L629,183 V174 H621 V161 H630 V146 H636 V160 H644 V173 H637 V182 L699,179 V174 H706 V165 H715 V142 H730 V174 H723 V183 H714 V191 H706 V198 H721 V202 H730 V212 H737 V219 H746 V222 H756 V225 H767 V231 H776 V235 H788 V240 H799 V246 H811 V241 H824 V234 H834 V227 H838 V219 H850 V201 H865 V210 H878 V198 H883 V190 L898,186 V218 H887 V229 H873 V239 H863 V249 H858 V263 H852 V282 H842 V295 L806,305 H820 V313 H834 V322 H844 V326 H858 V332 H869 V343 H884 V337 H901 V332 H919 V322 H938 V303 H956 V314 H970 V303 H973 V292 H996 L993,325 H979 V338 H965 V350 H951 V362 H944 V384 H926 V393 H903 V402 L850,413 V448 L930,462 1050,521 1140,760 140,755 183,495 362,446 405,437 410,400 332,394 310,376 310,357 329,361 327,344 311,343 310,333 301,333 301,325 293,325Z";
 d.PushClip(Geometry.Parse(roof));mask(.358,.65);mask(.12,.597,90);d.PushOpacityMask(new RadialGradientBrush(new GradientStopCollection(){new GradientStop(Colors.Black,0),new GradientStop(Colors.Black,.46),new GradientStop(Colors.Transparent,.99)}){Center=new Point(.512,.335),GradientOrigin=new Point(.512,.335),RadiusX=.39,RadiusY=.575});pic("makeup-hanart-low",0,0,1240,775,.98);pop();pop();pop();pop();pop();
 glow(966,813,494,97,"BAE4EFDE");glow(722,725,186,125,"D9E1EDDC");glow(1225,729,179,152,"ECDDEBDB");}
void section(string t,double x,double y,string more="",int w=H){
 mv(x+5,y);path("M-2,9 L-1,-11 L2,-8 L2,10Z","B3452F");pop();
 txt(t,x+20,y,22,D,F);if(more!="")rt(more,x+w,y,17,G);}
void data(string pairs,double x,double y,double gap=42){
 var set=pairs.Split('|');for(int i=0;i<set.Length;i++){
 double xx=x+i%2*300,yy=y+i/2*gap;string[] p=set[i].Split('=');
 txt(p[0],xx,yy,18,M,S,0,120);rt(p[1],xx+246,yy,19,p.Length>2?T:D);}}
void stats(string t,string vals,double x,double y,bool affinity){
 section(t,x,y);
 var words=a(affinity?"金 木 水 火 土":"长兵 刀剑 拳掌 弓箭 奇门");
 var nums=a(vals);
 for(int i=0;i<5;i++){double u=x+114*i;
 var ink=affinity?a("986214 196344 1B5D7B B34932 79583E")[i]:M;
 txt(words[i],u,y+56,18,ink,F);rt(nums[i]+(affinity?"%":""),u+90,y+56,18,D);
 if(affinity)bar(u,y+79,90,Int32.Parse(nums[i])/100.0,ink,3.5);}}


 string[] names=a("灵根亲和 逆天改命 福星高照 双修奇才 金身道胎 早起鸟");
 int[] quality={1,4,2,2,3,0};
 int[] picked(int set){int[] f={0,1,2};if(set>0)for(int j=0;j<3;j++)if(j!=set-2)f[j]+=3;return f;}
 string[] tone=a("206C56 24618C 71488C 834705 93251A");
 void badge(int id,double x,double y,double z=1){
 int n=quality[id];string ink=tone[n];mv(x,y,z);
 if(n<3){
 box(-73,-13.5,146,27,"BAFFFDF6",2,"84"+ink,1.15);
 line(-41,-7,-41,7,"73"+ink);
 }else if(n==3){
 string g="M-69,-14 H69 L78,-5 V5 L69,14 H-69 L-78,5 V-5Z";
 gp(g,"FFF5D9","FCE6A8",23,"986522",1.3);
 d.PushClip(Geometry.Parse(g));
 for(int j=-5;j<6;j++)for(int k=-2;k<=2;k++){
 mv(j*14,16*k+(j%2)*8);path("M-9.33,0 L-4.67,-8 H4.67 L9.33,0 L4.67,8 H-4.67Z","0BD9A444","31B87A15",.85);pop();}
 glow(3,0,64,24,"FAFFF7DD");pop();
 for(int j=0;j<2;j++){mv(0,0,1,j*180);
 path("M-76,-4 L-68,-11 H-49 M-76,4 L-68,11 H-49",null,"C5902F",1.1);
 dia(-69,0,3,"B47512");pop();}
 line(-41,-8,-41,8,"AFBA8734",1);
 }else{
 string g="M-70,-14 H70 V-10 Q70,-6 78,-6 L75,0 L78,6 Q70,6 70,10 V14 H-70 V10 Q-70,6 -78,6 L-75,0 L-78,-6 Q-70,-6 -70,-10Z";
 gp(g,"FAE1C7","FFE9D4",13,"AC3022",1.45);
 d.PushClip(Geometry.Parse(g));
 for(int j=0;j<2;j++){
 mv(0,0,1,180*j);
 path("M42,13 Q45,5 56,8 C50,3 61,-1 64,5 Q69,.5 73,1 L75,13Z","40D36F43");
 path("M48,11 H62 Q66,9 63,7 Q60,5 58,7 C56,4 61,2 64,4 Q65,-2 70,-2 Q74,-5 78,-5 M59,10 H70",null,"BBAC4A26",.94);
 path("M-68,-13 H68 V-10 L73,-6",null,"CD8739",1.2);pop();}
 glow(0,0,61,19,"D8FFF4E4");pop();
 box(-63,-10,20,20,"A53626",1,"D79553",.8);}
 pop();
 mid("绿蓝紫金红"[n].ToString(),x-53*z,y-.5*z,15.5*z,n==4?"FFF0C9":ink,F,18*z);
 mid(names[id],x+11*z,y-.5*z,20*z,n<3?D:ink,F,102*z);}
 void swatches(){
 start();paper();leaves();seal(104,72);txt("先天词条",147,71,26,D,F);rt("人物道途    /    品质纹样",1830,71,18,M,F);
 int[] which={5,0,2,4,1};string[] labels=a("绿色 蓝色 紫色 金色 红色");
 for(int j=0;j<5;j++){
 double x=267+346*j;
 mid(labels[j],x,207,21,tone[j],F);badge(which[j],x,293,1.91);
 badge(which[j],x,595,1);}
 line(111,381,1105,381,sep);line(1129,381,1463,381,sep);line(1485,381,1810,381,sep);
 mid("同款细边    ·    仅区分色彩",614,408,20,M,F);
 mid("切角金边    ·    龟甲锦",1305,408,20,G,F);mid("如意朱边    ·    描金云纹",1651,408,20,V,F);
 mid("人物面板原尺寸",960,523,20,D,F);
 line(108,523,832,523,sep);line(1088,523,1811,523,sep);
 save("grades",754);}


 void metal(double x,double y,int i,bool empty){
 const string brown="754622",cream="FFF3C3",yellow="ECC379",jade="0F6056";
 mv(x,y);glow(0,25,37,8,"465C4B35");
 if(i==3){dot(0,0,40,"69FCF4DB");path("M-40,0 A40,40 0 0 1 2,-40 M40,0 A40,40 0 0 1 31,25",null,G,1.5);dot(-40,0,2.2,G);}
 if(i==0){
 gp("M-31,-4 L-2,-18 L31,-5 L0,11Z",cream,"CD812C",60,brown,1.6);
 gp("M-31,-4 L0,11 L31,-5 V16 L0,31 L-31,16Z","DA6336","7C291B",90,brown,1.7);
 path("M-31,1 L0,16 L31,0 M-31,11 L0,26 L31,11 M-18,8 L-18,17 M-9,13 L-9,21 M20,7 L20,16",null,yellow,2.1);
 gp("M-17,-2 L-9,-11 L-16,-18 L-22,-16 L-23,-22 L-15,-28 L-18,-33 L-8,-30 Q-2,-34 4,-26 L12,-20 Q22,-19 16,-27 Q32,-27 22,-14 L14,-10 L15,-1 L9,2 L5,-5 L-7,-6 L-11,0Z",cream,"CB8436",77,brown,1.7);
 dot(-12,-24,1.8,brown);path("M-4,-27 Q7,-14 -3,-19 M2,-12 L10,-11",null,brown,1.8);}
 if(i==1){
 mv(3,-7,1,34);box(-4,15,8,32,brown,2,brown,1.6);
 for(int j=0;j<4;j++)line(-4,28+j*5,4,26+j*5,yellow,2);
 dot(0,0,25,"C08447",brown,1.6);dot(0,0,22,null,cream,2);
 gp("M0,-19 A19,19 0 1 0 .1,-19Z","C7FAE7","115A66",65,brown);
 path("M-17,-6 Q-2,-7 19,3 A19,19 0 0 1 -17,-6Z","6631817D");
 path("M-11,10 Q-2,17 9,12",null,"D6F8E4",1.4);
 for(int h=0;h<4;h++){mv(0,0,1,45+90*h);dia(0,-24,3,cream,brown);pop();}pop();}
 if(i==2){
 gp("M-29,35 L8,-15 L13,-10Z",yellow,brown,60,brown);
 path("M18,-14 Q34,-6 24,13 L23,22",null,G,1.6);dot(23,23,3,V);dot(23,30,1.8,G);
 mv(9,-13);
 for(int k=0;k<5;k++){mv(0,0,1,72*k);
 gp("M0,-3 C-21,-11 -1,-30 6,-17 Q13,-10 0,-3Z","FAE5A2","B74F33",20,brown,1.5);pop();}
 dot(0,0,8,"4FB69B",brown,1.6);dot(-2,-3,2,cream);pop();}
 if(i==3&&!empty){
 path("M-4,-23 C-5,-38 10,-38 4,-21 M0,19 L0,26 L-6,34 L3,31 L4,24Z",null,V,2.8);
 dot(0,0,23,"318773",brown,1.8);dot(0,0,20,null,"95E2C4",2);dot(0,0,11,"FFF1D3",brown,1.6);
 for(int j=0;j<4;j++){mv(0,0,1,j*90);path("M-12,-11 Q-9,-18 -4,-15 Q-2,-16 0,-19 Q3,-15 7,-15",null,"D0EDD0",1.5);pop();}
 box(-4,-25,8,7,yellow,1,brown);box(-3,21,6,4,yellow,1,brown);}
 if(i==3&&empty){line(-10,0,10,0,G,1.8);line(0,-10,0,10,G,1.8);}
 if(i==4){
 mv(0,2,1,35);oval(0,0,16,26,null,brown,9);oval(0,0,16,26,null,yellow,6);
 path("M-14,9 Q-10,22 -2,24",null,cream,2);dot(2,-23,13,"C5832F",brown,1.5);dot(2,-23,10,"3D9C85",jade,1.7);dot(-1,-26,3,"9DF8D3");pop();}
 if(i==5){
 gp("M0,-29 A23,23 0 1 0 24,4 Q-9,11 0,-29Z","BAECE6","244D69",89,brown,2);
 path("M-17,-13 Q-24,8 1,13",null,cream,2);
 dot(12,-11,8,"1F7976",G,2);dot(10,-14,2,P);
 path("M3,17 L3,23 L-1,32 L6,29 L6,21Z",T);dot(4,21,3,G);}
 pop();}
 void gear(bool off){
 section("手持法宝",R,163);section("随身饰品",R+194,163,off?"已佩戴   3 / 4":"已佩戴   4 / 4",H-194);
 line(R+177,210,R+177,305,sep);
 string[] names=a("镇山印 流光镜 凝神簪 长生佩 清心戒 月华环");
 for(int i=0;i<6;i++){
 double x=R+40+i*90+(i>=2?15:0);
 metal(x,243,i,off);mid(i==3&&off?"空位":names[i],x,302,18,i==3?V:D,F);}
 line(R,336,R+H,336,sep);
 txt("长生佩",R,371,20,V,F);txt("体 +3",R+80,371,17,T);
 txt(off?"佩戴后气血上限升至 86":"卸下后气血上限降至 80",R+160,371,17,M);
 rt(off?"佩戴":"卸下",R+505,371,19,V,F);arrow(R+534,371,V);}


 void J(int set=0,bool off=false){
 back(0);gear(off);
 txt("沈知远",A,164,36,D,F);txt("掌门",A+132,170,18,V,F);rt("听澜宗    ·    仙武双修",A+H,170,18,M,F);
 for(int i=0;i<2;i++){
 double x=A+i*300;
 txt(i==0?"练气   筑庐境":"武道   木胎境",x,226,19,D,F);
 rt(i==0?"84 / 120":"18 / 30",x+246,226,17,M);
 bar(x,251,246,i==0?.70:.60,i==0?"B37733":"268272",4);}
 section("先天词条",A,312,"大道之基   1,280");
 int[] ids=picked(set);
 for(int i=0;i<3;i++)badge(ids[i],A+78+195*i,367);
 for(int i=0;i<3;i++){
 double y=436+44*i;
 txt(a("寿元 灵气 真气")[i],A,y,18,M);
 bar(A+71,y,333,i==0?76.0/(off?80:86):i==1?440.0/600:.60,a("B84531 278571 B48636")[i],5.5);
 rt(new[]{off?"76 / 80 年":"76 / 86 年","440 / 600","36 / 60"}[i],A+H,y,18,D);}
 section("战斗属性",A,598,off?"体    40       气血上限    80":"体    43       气血上限    86");
 data("近战倍率=1.6 ×|术法倍率=1.6 ×|肉身减伤=10%|防具护甲=12|移动速度=103%|闪避概率=5%",A,649,44);
 section("修炼属性",A,812);
 data("练气效率=1.5 ×|武道效率=1.2 ×|自然回灵=2.5 / 秒|真气回复=主动换气",A,860);
 btn(A,984,"借物修行");txt("查看命格",A+248,984,19,T,F);arrow(A+351,984,T);
 section("先天资质",R,442);
 data("灵根=木 · 水=+|体质=长生木体|种族=人族|宗门=听澜宗|师傅=无|弟子=未收徒|炼丹师=二品|炼器师=一品",R,496);
 stats("灵根亲和","0 50 50 0 0",R,700,true);
 stats("武器熟练","128 86 42 16 35",R,861,false);
 save("J"+(set==0?"":"-"+set)+(off?"-empty":""));}


 void inventory(int i,double x,double y,double scale){
 mv(x,y,scale);glow(0,23,46,10,"595B4F3A");
 if(i==0){
 for(int k=0;k<3;k++){
 mv((k-1)*11,8-8*k,1,k*11);dot(0,0,23,"9EBCBF","355865",1.6);dot(0,0,19,null,"E8F5E6",2);
 dia(0,0,9,"395865","769BAB");dia(0,0,5,"ACB9B6");for(int l=0;l<4;l++){mv(0,0,1,90*l);path("M-5,-10 L-7,-13 H8 L5,-9 M0,-14 L-1,-10",null,"456772",1.3);pop();}pop();}}
 else if(i==1){for(int k=0;k<4;k++){mv(-22+14*k,14+(k%2)*7,1,28);oval(0,0,10,16,"E3AF5C","805332",1.5);path("M-1,-12 Q-4,0 0,12",null,"966B37");pop();}
 path("M-1,9 C-11,-4 -29,0 -34,-30 Q-7,-28 -1,-4 Q5,-31 36,-34 Q28,-9 5,-4 L0,9Z","39966C",T,1.8);}
 else{
 for(int j=-2;j<3;j++){mv(-8,31,.93,27*j);
 gp("M0,0 Q-21,-24 0,-65 Q9,-29 0,0Z","72B76B","10604A",115,"154E3B",1.4);line(0,-4,-2,-44,"A1D488",1.4);pop();}
 mv(8,-22,1.35);for(int j=0;j<5;j++){mv(0,0,1,j*72);path("M0,0 Q-10,-10 0,-15 Q11,-10 0,0Z",P,"B38744",.8);pop();}dot(0,0,4,"E4AB37");pop();}
 pop();}
 void other(int k){
 back(k);bool sect=k==1;
 txt(sect?"听澜宗":"春禾",A,185,38,D,F);txt(sect?"山门":"灵植",A+(sect?142:103),190,18,V,F);
 txt(sect?"小有名气   ·   掌门  沈知远":"听澜宗    ·    灵植弟子",A,237,18,M);
 if(sect){
 section("门庭概况",A,331);data("门人=2 人|空余床位=2 床|灵脉储量=860|灵田=6 块|口粮=18 份|交货=12 批",A,410,67);
 section("宗门仓库",A,649,"大殿仓箱");
 for(int j=0;j<3;j++){double x=152+191*j;inventory(j,x,753,1.22);
 mid(a("雪花钱 青露种 青露草")[j]+"    "+a("128 6 12")[j],x,837,19,D,F);}
 section("值守门人",R,193,"共 2 人");
 for(int i=0;i<2;i++){
 double y=299+i*129;
 txt(i==0?"春禾":"陆砚",R,y,25,D,F);txt(i==0?"灵植弟子":"仓务弟子",R,y+40,17,M);rt(i==0?"照料灵田":"仓务交货",R+505,y+18,19,T);arrow(R+535,y+18,T);}
 section("今日宗务",R,586);
 for(int i=0;i<3;i++){txt(a("灵田工单 仓务交货 今日口粮")[i],R,677+79*i,19,M);rt(new[]{"青露草  2 / 3 株","圆石  8 块","已备齐  2 / 2 份"}[i],R+H,677+79*i,20);}
 }else{
 section("人物状态",A,328,"铜皮境");
 for(int i=0;i<2;i++){double x=A+i*300;
 txt(i==0?"气血":"灵力",x,403,19,D,F);rt(i==0?"20 / 20":"16 / 20",x+246,403,18,M);bar(x,433,246,i==0?1:.8,i==0?V:T);}
 section("修行属性",A,518);
 data("灵根=木=+|信任=82|攻击力=4.0|每秒回灵=0.5|术法增幅=8%|闪避率=5%",A,592,59);
 section("近况",A,798);txt("正在照料灵田，收成后送往大殿仓箱。",A,862,20,M);
 section("灵田工单",R,193,"照料中");inventory(2,R+53,322,1.35);
 txt("青露草",R+142,307,25,D,F);rt("2 / 3 株",R+H,312,20,T);bar(R+142,355,H-142,.667,T);
 txt("交货地点",R,465,19,M);rt("大殿仓箱",R+H,465,20);txt("每日口粮",R,538,19,M);rt("面包或烤马铃薯   1 份",R+H,538,20);
 section("物资交易",R,679);
 for(int j=0;j<2;j++){double x=R+j*302;inventory(j,x+50,790,1.06);txt(j==0?"雪花钱":"小麦种子",x+115,768,20,D,F);txt(j==0?"1 枚":"6 粒",x+115,813,18,M);}
 arrow(R+265,791,G);mid("「 掌门，这块田往后让我来照看吧。 」",957,961,23,D,F);}
 btn(A,973,sect?"俯瞰山门":"门下派工");string label=sect?"门人名册":"交谈";
 txt(label,A+242,974,19,T,F);arrow(A+268+label.Length*19,974,T);
 btn(R+H-192,973,sect?"查看宗务":"查看交易");save(sect?"K":"NPC");}

public void Draw(string dir){root=dir;dest=Path.Combine(dir,"docs/concepts/ui-qingzhu/.preview");for(int j=0;j<5;j++){J(j);J(j,true);}other(1);other(2);swatches();}}