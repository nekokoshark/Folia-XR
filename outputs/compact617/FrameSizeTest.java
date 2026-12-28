package top.izuna.foliamajor;
public final class FrameSizeTest{
 static float[] identity(){return new float[]{1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1};}
 static void check(float[] a,int h){float s=(float)4000/h;if(Math.abs(a[5]-s)>1e-6||Math.abs(a[13]-(1-s))>1e-6)throw new AssertionError();}
 public static void main(String[] a){
  CompactBuffer.FrameSize f=new CompactBuffer.FrameSize();
  f.queue(4000);float[] m=identity();f.transform(m,100);check(m,4000);
  f.queue(1728);m=identity();f.transform(m,100);check(m,4000);
  m=identity();f.transform(m,101);check(m,1728);
  f.queue(4000);m=identity();f.transform(m,101);check(m,1728);
  m=identity();f.transform(m,102);check(m,4000);
  System.out.println("FRAME_SIZE_PASS stale timestamp never adopts new size");
 }
}