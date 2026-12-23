package br.com.morp.visor;

public final class Framing {
    public static final class Crop {
        public final float x,y,w,h;
        public Crop(float x,float y,float w,float h){this.x=x;this.y=y;this.w=w;this.h=h;}
    }
    public static Crop fit(float srcRatio,float targetRatio,float scale,float x,float y){
        float w=Math.min(1f,targetRatio/srcRatio)*scale;
        float h=Math.min(1f,srcRatio/targetRatio)*scale;
        return new Crop(Math.max(0,Math.min(1-w,x-w/2)),Math.max(0,Math.min(1-h,y-h/2)),w,h);
    }
    // Local, deterministic photographic composition. Measures local structure, contrast,
    // boundary cuts, centering and thirds. No object recognition or remote service.
    public static Crop suggest(float[] luma,int width,int height,float targetRatio){
        if(width<4||height<4||luma.length<width*height) throw new IllegalArgumentException("image");
        float[] energy=new float[width*height];
        float total=0;
        for(int y=1;y<height-1;y++)for(int x=1;x<width-1;x++){
            int i=y*width+x;
            float e=Math.abs(luma[i+1]-luma[i-1])+Math.abs(luma[i+width]-luma[i-width]);
            float center=1f-0.32f*(float)Math.hypot((x+.5)/width-.5,(y+.5)/height-.5);
            energy[i]=e*center;total+=energy[i];
        }
        float src=(float)width/height;
        Crop initial=fit(src,targetRatio,.94f,.5f,.5f),best=initial;
        if(total<width*height*.35f)return initial;
        double bestScore=Double.NEGATIVE_INFINITY;
        for(float scale:new float[]{.68f,.80f,.91f,1f}){
            for(float cy=.24f;cy<=.77f;cy+=.12f)for(float cx=.24f;cx<=.77f;cx+=.12f){
                Crop c=fit(src,targetRatio,scale,cx,cy);
                double sum=0,wx=0,wy=0,edge=0;
                int left=Math.max(1,(int)(c.x*width)),right=Math.min(width-1,(int)((c.x+c.w)*width));
                int top=Math.max(1,(int)(c.y*height)),bottom=Math.min(height-1,(int)((c.y+c.h)*height));
                for(int y=top;y<bottom;y++)for(int x=left;x<right;x++){
                    float e=energy[y*width+x];sum+=e;wx+=e*x;wy+=e*y;
                    if(x-left<2||right-x<=2||y-top<2||bottom-y<=2)edge+=e;
                }
                if(sum<1)continue;
                double u=(wx/sum/width-c.x)/c.w,v=(wy/sum/height-c.y)/c.h;
                double thirds=Math.min(Math.abs(u-1./3),Math.abs(u-2./3));
                double density=sum/Math.max(1,(right-left)*(bottom-top));
                double score=1.2*sum/total+0.28*Math.log1p(density)-0.65*edge/sum-0.42*thirds-.18*Math.abs(v-.48)+.12*scale;
                if(score>bestScore){bestScore=score;best=c;}
            }
        }
        return best;
    }

    // Search a textured patch near the previous location; normalized correlation
    // tolerates moderate changes in brightness. Null means confidence was lost.
    public static float[] displacement(float[] before,float[] after,int w,int h,float cx,float cy){
        if(before==null||after==null||before.length!=w*h||after.length!=w*h)return null;
        int radius=5,range=5;
        int x=Math.max(radius+range,Math.min(w-radius-range-1,Math.round(cx*w)));
        int y=Math.max(radius+range,Math.min(h-radius-range-1,Math.round(cy*h)));
        if(w<22||h<22)return null;
        int n=(2*radius+1)*(2*radius+1);double sum=0,sq=0;
        for(int j=-radius;j<=radius;j++)for(int i=-radius;i<=radius;i++){double t=before[(y+j)*w+x+i];sum+=t;sq+=t*t;}
        double var=sq-sum*sum/n;if(var<n*12)return null;
        double best=-2;int bx=0,by=0;
        for(int dy=-range;dy<=range;dy++)for(int dx=-range;dx<=range;dx++){
            double s=0,q=0,c=0;
            for(int j=-radius;j<=radius;j++)for(int i=-radius;i<=radius;i++){double a=before[(y+j)*w+x+i],b=after[(y+j+dy)*w+x+i+dx];s+=b;q+=b*b;c+=a*b;}
            double variance=q-s*s/n;if(variance<n*12)continue;
            double score=(c-sum*s/n)/Math.sqrt(var*variance)-.001*(Math.abs(dx)+Math.abs(dy));
            if(score>best){best=score;bx=dx;by=dy;}
        }
        return best>=.78?new float[]{(float)bx/w,(float)by/h,(float)best}:null;
    }
}
