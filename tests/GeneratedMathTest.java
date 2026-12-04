import cn.study.machine.MathTutor;
import java.util.Random;

/** Independent integer oracle for the supported bounded arithmetic domain. */
public final class GeneratedMathTest {
    private static long gcd(long a,long b) {
        while(b!=0){long r=a%b; a=b; b=r;}
        return Math.abs(a);
    }
    private static void check(String question,String answer){
        String actual=MathTutor.solve(question).answer();
        if(!answer.equals(actual))throw new AssertionError(question+" expected "+answer+" got "+actual);
    }
    public static void main(String[] args){
        Random rng=new Random(20261204);
        for(int i=0;i<250;i++){
            int a=rng.nextInt(99)-49,b=1+rng.nextInt(20),c=rng.nextInt(99)-49,d=1+rng.nextInt(20);
            long n=a*d+c*b,den=b*d,g=gcd(n,den);
            check(a+"/"+b+"+"+c+"/"+d,den/g==1?String.valueOf(n/g):n/g+"/"+den/g);
            int x=rng.nextInt(101)-50;
            check(b+"x+"+a+"="+(b*x+a),"x = "+x);
        }
        System.out.println("Passed 250 rational sums and 250 linear equations (seed 20261204).");
    }
}
