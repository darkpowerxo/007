import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
class ModernArt {
 static Graphics2D g;
 static void color(int n){g.setColor(new Color(n));}
 static void disc(int x,int y,int r){g.fillOval(x-r,y-r,2*r,2*r);}
 static void label(String s,int x,int y,int size){
  g.setFont(new Font("Arial Narrow",Font.BOLD,size));
  g.drawString(s,x-g.getFontMetrics().stringWidth(s)/2,y);
 }
 public static void main(String[] args)throws Exception{
  var im=new BufferedImage(1920,1920,2);
  g=im.createGraphics();g.scale(4,4);g.translate(240,240);
  g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  color(0xa5a2a5);disc(0,0,239);
  g.setPaint(new LinearGradientPaint(-240,-240,240,240,new float[]{0,.18f,.31f,.53f,.74f,.84f,1},new Color[]{new Color(0x101013),new Color(0x48474a),new Color(0x0d0c0e),new Color(0x040406),new Color(0x101013),new Color(0x39383c),new Color(0x040405)}));disc(0,0,237);
  color(0xffffff);g.rotate(0);
  for(int i=0;i<72;i++){
   g.fillRect(-1,-233,i%6==0?3:1,i%6==0?20:10);
   if(i%6==0)label(i%18==0?"NESW".substring(i/18,i/18+1):""+(i/2),0,i%18==0?-189:-192,i%18==0?29:21);
   g.rotate(Math.PI/36);
  }
  g.rotate(0);color(0x666568);disc(0,0,185);color(0);disc(0,0,184);
  g.setClip(new Ellipse2D.Double(-182,-182,364,364));color(0x1b191d);g.setStroke(new BasicStroke(3));
  for(int j=-9;j<=9;j++)for(int i=-2;i<2;i++){
   int x=i*106,y=j*20,d=i%2==0?10:-10;
   g.draw(new CubicCurve2D.Double(x,y,x+35,y-d,x+71,y-d,x+106,y));
  }
  g.setClip(null);color(0xe3b597);g.setStroke(new BasicStroke(2));
  color(0xffffff);g.fillPolygon(new int[]{-10,0,10},new int[]{-160,-179,-160},3);
  color(0x686569);disc(-119,0,64);color(0xc0b0d);disc(-119,0,63);
  g.translate(119,0);g.setPaint(new GradientPaint(-42,-42,new Color(0xb28266),32,32,new Color(0xf4ceae),true));disc(0,0,63);color(0xc0b0d);disc(0,0,47);
  for(int i=0;i<60;i++){
   if(i%15>=2&&i%15<=13)g.fillRect(-1,-62,1,i%5==0?11:6);
   g.rotate(Math.PI/30);
  }
  label("12",0,-50,14);label("3",55,5,14);label("6",0,60,14);label("9",-55,5,14);
  color(0x272527);g.setStroke(new BasicStroke(1));for(int i=9;i<43;i+=5)g.drawOval(-i,-i,i*2,i*2);

  output(im,"face",720);
  for(int i=0;i<8;i++){
   var moon=new BufferedImage(252,252,2);
   double phase=i*Math.PI/4;
   for(int x=0;x<252;x++) for(int y=0;y<252;y++){
    double dx=(x-125.5)/126,dy=(y-125.5)/126,d=dx*dx+dy*dy;
    if(d>1)continue;
    double z=Math.sqrt(1-d);
    boolean lit=dx*Math.sin(phase)-z*Math.cos(phase)>0;
    int l=(int)((lit?197:42)*(1-.8*Math.exp(-4*d)));
    moon.setRGB(x,y,new Color(l,l+1,l+5).getRGB());
   }
   output(moon,"moon"+i,189);
  }
  for(String name:new String[]{"hour","minute","seconds"}){
   int r=name.equals("seconds")?240:64;
   var hand=new BufferedImage(r*4,r*4,2);
   g=hand.createGraphics();g.scale(2,2);g.translate(r,r);
   g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   color(0xeeeef1);
   if(r==240){color(0xedbe99);disc(0,-184,5);}
   else{
    boolean hour=name.equals("hour");
    g.setStroke(new BasicStroke(hour?6:4,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    g.drawLine(0,0,0,hour?-27:-42);disc(0,0,5);
   }
   output(hand,name,r*3);
  }
  g=im.createGraphics();g.scale(4,4);g.translate(240,240);
  g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  color(0xffffff);label("10:08",0,-82,93);color(0xc4c3c7);label("Fri 15 Aug",0,-46,23);
  color(0xedbe99);disc(153,-102,5);label("85%",0,8,21);label("BPM",-119,-14,21);
  color(0xffffff);label("72",-119,23,38);label("19\u00b0",0,37,21);
  g.drawImage(ImageIO.read(new File("modern/src/main/res/drawable-nodpi/moon3.png")),-63,56,126,126,null);
  label("85%",0,129,30);
  g.setStroke(new BasicStroke(5,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
  g.drawLine(119,0,96,-14);g.drawLine(119,0,150,-28);disc(119,0,5);
  output(im,"preview",480);
 }
 static void output(BufferedImage im,String name,int size)throws Exception{
  var out=new BufferedImage(size,size,2);
  out.createGraphics().drawImage(im.getScaledInstance(size,size,Image.SCALE_AREA_AVERAGING),0,0,null);
  ImageIO.write(out,"png",new File("modern/src/main/res/drawable-nodpi/"+name+".png"));
 }
}
