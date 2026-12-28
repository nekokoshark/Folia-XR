package top.izuna.foliamajor;
public final class BudgetTest {
  private static void eq(int a,int b){if(a!=b)throw new AssertionError(a+" != "+b);}
  public static void main(String[] args) {
    FrameBudget b=new FrameBudget();
    eq(b.rate(1000,false,false),10);
    b.interact(1000);eq(b.rate(1001,false,false),45);eq(b.rate(2100,false,false),10);
    b.thermal(2200,true);eq(b.rate(2200,false,false),6);
    b.interact(2300);eq(b.rate(2301,false,false),45);eq(b.rate(3401,false,false),6);
    eq(b.rate(3401,true,true),45);eq(b.rate(3401,true,false),8);
    b.reset();eq(b.rate(3500,false,false),6);
    System.out.println("BUDGET_PASS UI idle 10/6; active motion 45; playback 45 unchanged");
  }
}