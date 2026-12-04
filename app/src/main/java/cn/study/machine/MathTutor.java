package cn.study.machine;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Exact rational arithmetic. The grammar accepts numbers, x, + - * / %, and parentheses. */
public final class MathTutor {
    public record Lesson(String answer, String hint, List<String> steps, String topic) {}
    private record Fraction(BigInteger n, BigInteger d) {
        Fraction {
            if (d.signum() == 0) throw new IllegalArgumentException("除数不能为零");
            BigInteger gcd = n.gcd(d).multiply(BigInteger.valueOf(d.signum()));
            n = n.divide(gcd);
            d = d.divide(gcd);
            if (n.bitLength() + d.bitLength() > 4096) throw new IllegalArgumentException("数值过大");
        }
        Fraction(long a) { this(BigInteger.valueOf(a), BigInteger.ONE); }
        Fraction plus(Fraction b) { return new Fraction(n.multiply(b.d).add(b.n.multiply(d)), d.multiply(b.d)); }
        Fraction neg() { return new Fraction(n.negate(), d); }
        Fraction times(Fraction b) { return new Fraction(n.multiply(b.n), d.multiply(b.d)); }
        Fraction over(Fraction b) { return times(new Fraction(b.d, b.n)); }
        boolean zero() { return n.signum() == 0; }
        public String toString() { return d.equals(BigInteger.ONE) ? n.toString() : n + "/" + d; }
    }
    private record Linear(Fraction a, Fraction b) {
        Linear(Fraction constant) { this(new Fraction(0), constant); }
        Linear scale(Fraction k) { return new Linear(a.times(k), b.times(k)); }
        Linear plus(Linear v) { return new Linear(a.plus(v.a), b.plus(v.b)); }
        Fraction at(Fraction x) { return a.times(x).plus(b); }
        public String toString() { return a.zero() ? b.toString() : a + "×x + (" + b + ")"; }
    }
    private static final class Parser {
        final String input;
        final List<String> steps;
        int pos;
        Parser(String s, List<String> steps) { input=s; this.steps=steps; }
        boolean take(char c) {
            if (pos < input.length() && input.charAt(pos)==c) { pos++; return true; }
            return false;
        }
        Linear parse() {
            Linear v=sum();
            if (pos!=input.length()) throw new IllegalArgumentException("暂不支持此符号或题型");
            return v;
        }
        Linear sum() {
            Linear v=product();
            while (pos<input.length() && "+-".indexOf(input.charAt(pos))>=0) {
                char op=input.charAt(pos++); Linear r=product();
                Linear next=v.plus(op=='+' ? r : r.scale(new Fraction(-1)));
                steps.add("("+v+") "+op+" ("+r+") = "+next); v=next;
            }
            return v;
        }
        Linear product() {
            Linear v=atom();
            while (pos<input.length()) {
                char op=input.charAt(pos);
                if (op=='*'||op=='/') pos++;
                else if (op=='x'||op=='(') op='*';
                else break;
                Linear r=atom(); Linear next;
                if (op=='/' && r.a.zero()) next=v.scale(new Fraction(1).over(r.b));
                else if (op=='*' && v.a.zero()) next=r.scale(v.b);
                else if (op=='*' && r.a.zero()) next=v.scale(r.b);
                else throw new IllegalArgumentException("目前仅支持常数除法和一次方程");
                steps.add("("+v+") "+op+" ("+r+") = "+next); v=next;
            }
            return v;
        }
        Linear atom() {
            if (take('-')) return atom().scale(new Fraction(-1));
            if (take('+')) return atom();
            Linear v;
            if (take('(')) {
                v=sum(); if (!take(')')) throw new IllegalArgumentException("缺少右括号");
            } else if (take('x')) v=new Linear(new Fraction(1), new Fraction(0));
            else {
                int start=pos;
                while (pos<input.length() && "0123456789.".indexOf(input.charAt(pos))>=0) pos++;
                String raw=input.substring(start,pos);
                if (!raw.matches("[0-9]+(\\.[0-9]+)?|\\.[0-9]+")) throw new IllegalArgumentException("请检查数字、运算符和括号");
                int dot=raw.indexOf('.');
                v=new Linear(new Fraction(new BigInteger(raw.replace(".","")),BigInteger.TEN.pow(dot<0?0:raw.length()-dot-1)));
            }
            if (take('%')) v=v.scale(new Fraction(BigInteger.ONE,BigInteger.valueOf(100)));
            return v;
        }
    }
    public static Lesson solve(String input) {
        if (input.length()>256) throw new IllegalArgumentException("单题最多支持 256 个字符");
        Lesson special = specialForm(input.trim());
        if (special != null) return special;
        String s=input.trim().replace('×','*').replace('÷','/').replace('：','/').replace(':','/').replace('（','(').replace('）',')').replace('＝','=').replace('−','-').replace('％','%').replace('X','x');
        if(s.matches("(?s).*\\d\\s+\\d.*")) throw new IllegalArgumentException("请补全数字之间的运算符");
        s=s.replaceAll("\\s+","");
        if(s.endsWith("=")) s=s.substring(0,s.length()-1);
        String[] sides=s.split("=",-1);
        List<String> steps=new ArrayList<>();
        Linear left=new Parser(sides[0],steps).parse();
        if(sides.length==1 && left.a.zero()) {
            if(steps.isEmpty()) steps.add("将数值化为最简形式："+left.b);
            return new Lesson(left.b.toString(),"先找括号，再判断乘除和加减的顺序。",steps,"有理数运算");
        }
        if(sides.length!=2) throw new IllegalArgumentException("含未知数的题目需要一个等号");
        Linear right=new Parser(sides[1],steps).parse();
        if(s.indexOf('x')<0) {
            boolean same=left.b.equals(right.b);
            steps.add("左边为 "+left.b+"，右边为 "+right.b+"。");
            return new Lesson(same?"等式成立":"等式不成立","分别算出等号两边，再比较结果。",steps,"等式核对");
        }
        Linear delta=left.plus(right.scale(new Fraction(-1)));
        steps.add("移项并合并同类项："+delta.a+"×x = "+delta.b.neg());
        if(delta.a.zero()) return new Lesson(delta.b.zero()?"任意实数":"无解","先把未知数项移到同一侧。",steps,"一次方程");
        Fraction x=delta.b.neg().over(delta.a);
        if(!left.at(x).equals(right.at(x))) throw new IllegalStateException("代入校验失败");
        steps.add("两边同除以 "+delta.a+"，得 x = "+x);
        steps.add("代回原式，两边均为 "+left.at(x));
        return new Lesson("x = "+x,"先去括号，把含 x 的项移到同一侧。",steps,"一次方程");
    }
    private static Lesson specialForm(String text) {
        Matcher rectangle=Pattern.compile("(长方形面积|长方形周长|三角形面积)[：:]\\s*([0-9]+(?:\\.[0-9]+)?)\\s*[,，]\\s*([0-9]+(?:\\.[0-9]+)?)").matcher(text);
        if(rectangle.matches()){
            String kind=rectangle.group(1),a=rectangle.group(2),b=rectangle.group(3);
            List<String> steps=new ArrayList<>();
            if(new Parser(a,steps).parse().b.zero()||new Parser(b,steps).parse().b.zero())throw new IllegalArgumentException("长度须为正数");
            String formula=kind.equals("长方形周长")?"2*("+a+"+"+b+")":a+"*"+b+(kind.equals("三角形面积")?"/2":"");
            steps.add("使用相同长度单位，代入公式："+formula);
            Fraction value=new Parser(formula,steps).parse().b;
            return new Lesson(value.toString(),"先确认给的是长和宽，或三角形的底和对应高。",steps,kind);
        }
        Matcher quadraticGeneral=Pattern.compile("([+-]?[0-9]*)x(?:²|\\^2)([+-][0-9]*)x([+-][0-9]+)=0").matcher(text.replace(" ",""));
        if(quadraticGeneral.matches()){
            BigInteger a=coefficient(quadraticGeneral.group(1)),b=coefficient(quadraticGeneral.group(2)),c=new BigInteger(quadraticGeneral.group(3));
            if(a.signum()==0)throw new IllegalArgumentException("二次项系数须非零");
            BigInteger disc=b.multiply(b).subtract(a.multiply(c).multiply(BigInteger.valueOf(4)));
            List<String> steps=new ArrayList<>();
            steps.add("计算判别式 b² − 4ac = "+disc);
            if(disc.signum()<0)return new Lesson("无实数解","先判断判别式的符号。",steps,"二次方程");
            BigInteger lo=BigInteger.ZERO,hi=BigInteger.ONE.shiftLeft((disc.bitLength()+1)/2+1);
            while(hi.subtract(lo).compareTo(BigInteger.ONE)>0){BigInteger mid=lo.add(hi).shiftRight(1);if(mid.multiply(mid).compareTo(disc)<=0)lo=mid;else hi=mid;}
            if(!lo.multiply(lo).equals(disc))throw new IllegalArgumentException("暂支持判别式为完全平方数的有理根");
            Fraction root1=new Fraction(b.negate().add(lo),a.shiftLeft(1)),root2=new Fraction(b.negate().subtract(lo),a.shiftLeft(1));
            for(Fraction x:new Fraction[]{root1,root2}){
                Fraction check=x.times(x).times(new Fraction(a,BigInteger.ONE)).plus(x.times(new Fraction(b,BigInteger.ONE))).plus(new Fraction(c,BigInteger.ONE));
                if(!check.zero())throw new IllegalStateException("根校验失败");
            }
            steps.add("将 a、b 和判别式代入求根公式，分母为 "+a.shiftLeft(1));steps.add("代回原式，两根对应的左边均为 0。");
            return new Lesson(root1.equals(root2)?"x = "+root1:"x = "+root1+" 或 "+root2,"整理为 ax²+bx+c=0，找出三个系数。",steps,"二次方程");
        }
        Matcher quadratic=Pattern.compile("x[²2]\\s*=\\s*([0-9]{1,9})").matcher(text.replace("^2","²"));
        if(quadratic.matches() && !text.startsWith("x2")) {
            long n=Long.parseLong(quadratic.group(1)), root=(long)Math.sqrt(n);
            if(root*root!=n) throw new IllegalArgumentException("目前仅支持完全平方数的开方题");
            String answer=root==0?"x = 0":"x = ±"+root;
            return new Lesson(answer,"想想哪两个数平方后相等。",java.util.Arrays.asList("对两边开平方，得到 |x| = "+root,"代回验证："+root+" × "+root+" = "+n+"，取负数平方结果相同。"),"平方方程");
        }
        Matcher unit=Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*(毫米|厘米|米|千米|克|千克|秒|分钟|小时)\\s*(?:换算成|等于多少|换成)\\s*(毫米|厘米|米|千米|克|千克|秒|分钟|小时)[？?]?").matcher(text);
        if(unit.matches()) {
            String[] names={"毫米","厘米","米","千米","克","千克","秒","分钟","小时"};
            long[] factors={1,10,1000,1000000,1,1000,1,60,3600};
            int[] groups={0,0,0,0,1,1,2,2,2};
            int a=java.util.Arrays.asList(names).indexOf(unit.group(2)),b=java.util.Arrays.asList(names).indexOf(unit.group(3));
            if(groups[a]!=groups[b]) throw new IllegalArgumentException("两种单位的物理量不同");
            List<String> steps=new ArrayList<>();
            Linear value=new Parser(unit.group(1)+"*"+factors[a]+"/"+factors[b],steps).parse();
            return new Lesson(value.b+" "+names[b],"先换成同一种基本单位。",steps,"单位换算");
        }
        Matcher stat=Pattern.compile("(平均数|中位数|极差)[：:]([0-9.,，、 +\\-]+)").matcher(text);
        if(stat.matches()) {
            List<Fraction> values=new ArrayList<>();
            for(String raw:stat.group(2).trim().split("[,，、 ]+")) values.add(new Parser(raw,new ArrayList<>()).parse().b);
            values.sort((a,b)->a.n.multiply(b.d).compareTo(b.n.multiply(a.d)));
            int n=values.size();Fraction result;
            String method;
            if(stat.group(1).equals("平均数")){
                Fraction sum=new Fraction(0); for(Fraction v:values) sum=sum.plus(v);
                result=sum.over(new Fraction(n));method="总和 "+sum+" 除以数据个数 "+n;
            }else if(stat.group(1).equals("极差")){
                result=values.get(n-1).plus(values.get(0).neg());method="用最大值减去最小值";
            }else{
                result=values.get((n-1)/2).plus(values.get(n/2)).over(new Fraction(2));method="取中间位置的值，偶数个时取中间两项的平均数";
            }
            return new Lesson(result.toString(),"先把数据从小到大排列。",java.util.Arrays.asList("排序："+values,method+"，得到 "+result),"基础统计");
        }
        return null;
    }
    private static BigInteger coefficient(String value){
        if(value.isEmpty()||value.equals("+"))return BigInteger.ONE;
        return value.equals("-")?BigInteger.ONE.negate():new BigInteger(value);
    }
}
