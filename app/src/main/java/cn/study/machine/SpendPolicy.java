package cn.study.machine;

import java.math.BigDecimal;

public final class SpendPolicy {
    private SpendPolicy() {}
    public static void allowRoute(String mode,String route,String model) {
        if ("local".equals(route)||"self".equals(route)) return;
        if ("free".equals(route) && ("saving".equals(mode)||"precision".equals(mode))
            && model.matches("[a-zA-Z0-9_.-]+/[a-zA-Z0-9_.-]+:free")) return;
        if ("paid".equals(route) && "precision".equals(mode)
            && model.matches("[a-zA-Z0-9_.-]+/[a-zA-Z0-9_.-]+") && !model.equals("openrouter/auto")) return;
        throw new IllegalArgumentException("当前费用模式或模型名称不允许此请求");
    }
    public static void checkBudget(String authorized,String ceiling,String remaining,boolean renewable,boolean includesByok) {
        BigDecimal parent=amount(authorized), cap=amount(ceiling), left=amount(remaining);
        if(parent.signum()<=0||cap.signum()<=0||cap.compareTo(parent)>0||left.signum()<=0||left.compareTo(cap)>0||renewable||!includesByok)
            throw new IllegalArgumentException("服务端额度不符合家长预算，需要非重置、含 BYOK 的专用限额密钥");
    }
    private static BigDecimal amount(String raw) {
        if(raw==null||!raw.matches("[0-9]{1,8}(\\.[0-9]{1,12})?"))throw new IllegalArgumentException("金额或额度缺失");
        return new BigDecimal(raw);
    }
}
