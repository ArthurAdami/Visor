package br.com.morp.visor;
import java.util.Random;
public class FramingTest {
    static int checks=0;
    static void check(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
    static void valid(Framing.Crop c,float src,float target){check(c.x>=0&&c.y>=0&&c.x+c.w<=1.00001&&c.y+c.h<=1.00001&&c.w>0&&c.h>0,"bounds");check(Math.abs(c.w*src/c.h-target)<1e-4,"aspect");}
    public static void main(String[] args){
        int w=48,h=64;float src=(float)w/h;float[] flat=new float[w*h];
        for(float r:new float[]{.75f,.8f,1f,9f/16}){
            for(float x:new float[]{-1,0,.5f,1,2})for(float y:new float[]{-1,0,.5f,1,2})valid(Framing.fit(src,r,.77f,x,y),src,r);
            valid(Framing.suggest(flat,w,h,r),src,r);
        }
        float[] textured=new float[w*h];Random random=new Random(71);for(int y=29;y<44;y++)for(int x=24;x<39;x++)textured[y*w+x]=20+random.nextInt(230);
        for(float r:new float[]{.75f,.8f,1f,9f/16})valid(Framing.suggest(textured,w,h,r),src,r);
        float[] shifted=new float[w*h];for(int y=0;y<h-2;y++)for(int x=0;x<w-3;x++)shifted[(y+2)*w+x+3]=textured[y*w+x];
        float[] motion=Framing.displacement(textured,shifted,w,h,31f/w,36f/h);
        check(motion!=null,"track confidence");check(Math.abs(motion[0]-3f/w)<.001&&Math.abs(motion[1]-2f/h)<.001,"translation");check(Framing.displacement(flat,flat,w,h,.5f,.5f)==null,"flat scene must abstain");
        System.out.println(checks+" checks passed");
    }
}
