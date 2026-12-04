import cn.study.machine.SpendPolicy;
public class SpendTest {
 public static void main(String[] args){
 int checked=0;
 for(String mode:new String[]{"offline","saving","precision"}) for(String route:new String[]{"local","self","free","paid"}){
 String model=route.equals("free")?"test/model:free":"test/model";
 boolean expected=route.equals("local")||route.equals("self")||(route.equals("free")&&!mode.equals("offline"))||(route.equals("paid")&&mode.equals("precision"));
 try{SpendPolicy.allowRoute(mode,route,model);if(!expected)throw new AssertionError();}catch(IllegalArgumentException e){if(expected)throw new AssertionError();}
 checked++;
 }
 SpendPolicy.checkBudget("1","0.75","0.5",false,true);
 String[][] bad={{"1","2","1"},{"0","0","0"},{"2","1","0"},{"2","1","2"},{"1","null","1"},{"NaN","1","1"}};
 for(var b:bad){try{SpendPolicy.checkBudget(b[0],b[1],b[2],false,true);throw new AssertionError();}catch(IllegalArgumentException expected){}}
 for(boolean renew:new boolean[]{true,false}){try{SpendPolicy.checkBudget("1","1","1",renew,renew);throw new AssertionError();}catch(IllegalArgumentException expected){}}
 System.out.println("Passed "+checked+" mode/route combinations and 9 budget cases.");
 }
}
