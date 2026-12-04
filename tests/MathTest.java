import cn.study.machine.MathTutor;
public class MathTest {
 public static void main(String[] args) {
 String[][] valid={{"2+3×4","14"},{"(2+3)*4","20"},{"1/3+1/6","1/2"},{"0.1+0.2","3/10"},{"20%*80","16"},{"6：9","2/3"},{"2(x+1)=8","x = 3"},{"x=x","任意实数"},{"x=x+2","无解"},{"2/-3","-2/3"},{"1+2=","3"},{"2+3=5","等式成立"},{"3+4=9","等式不成立"},{"x^2=49","x = ±7"},{"x^2-5x+6=0","x = 3 或 2"},{"2x²+4x+2=0","x = -1"},{"x²+2x+5=0","无实数解"},{"三角形面积：3,4","6"},{"长方形周长：5,3","16"},{"1.5千米换成米","1500 米"},{"平均数：2,3,4","3"},{"中位数：1,2,5,8","7/2"},{"极差：-1,8,0","9"}};
 for(var c:valid) if(!MathTutor.solve(c[0]).answer().equals(c[1])) throw new AssertionError(c[0]);
 String[] invalid={"1/0","1..5","(3+2","x*x=1","1=2=3","1 2","2克换成米","x^2=3","alert(1)","3+",""};
 for(var c:invalid) {try {MathTutor.solve(c); throw new AssertionError(c);} catch(IllegalArgumentException expected) {}}
 System.out.println("Passed "+valid.length+" exact-answer cases and "+invalid.length+" rejection cases.");
 }
}
