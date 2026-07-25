package org.erbu.service.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 本地生活服务平台 - 知识库工具（内存版）
 */
@Component
public class LocalLifeKbTools {

    private static final Pattern TOKEN_SPLIT = Pattern.compile("[\\s，。,\\.？?！!；;：:\\-_/\\\\|【】\\[\\]（）()]+");

    private static final List<Faq> FAQS = List.of(
            // 2.1 账号相关
            new Faq("如何注册平台账号？", "点击首页右上角“注册”按钮，输入手机号，获取验证码后完成注册。支持手机号+验证码快捷登录。"),
            new Faq("忘记密码怎么办？", "在登录页面点击“忘记密码”，通过手机号验证后即可重置密码。"),
            new Faq("如何注销账号？", "进入“我的”→“设置”→“账号与安全”→“注销账号”，按提示操作。注销后账号信息不可恢复。"),

            // 2.2 优惠券相关
            new Faq("优惠券如何领取？", "两种方式：1）店铺优惠券：进入店铺详情页点击“领券”；2）平台优惠券：首页“领券中心”领取平台通用券。"),
            new Faq("优惠券如何使用？", "下单时系统自动匹配可用优惠券，也可在订单页手动选择。每笔订单限用一张。"),
            new Faq("优惠券过期了怎么办？", "过期优惠券自动失效，无法恢复使用。请在有效期内使用。"),
            new Faq("为什么领不到优惠券？", "可能原因：1）优惠券已领完（每日限量）；2）每个用户限领一张；3）活动已结束。"),
            new Faq("秒杀券和普通券有什么区别？", "秒杀券是限时限量抢购的优惠券，通常折扣力度更大，需在秒杀活动期间抢购。"),

            // 2.3 订单与支付
            new Faq("下单后如何查看订单状态？", "进入“我的”→“我的订单”，可查看全部订单及状态（待支付、待使用、已使用、已退款）。"),
            new Faq("下单后可以取消吗？", "未支付订单15分钟内自动取消，也可手动取消。已支付但未使用的订单可申请退款。"),
            new Faq("退款多久到账？", "商家确认后，退款通常在1-3个工作日内原路返回。"),
            new Faq("支持哪些支付方式？", "支持微信支付、支付宝、云闪付。"),

            // 2.4 店铺与评价
            new Faq("如何找到附近的店铺？", "首页默认按距离推荐附近店铺，也可开启定位或使用地图模式浏览。"),
            new Faq("如何给店铺评价？", "订单使用完成后，进入订单详情页点击“评价”，可对店铺进行评分和文字评价。"),
            new Faq("评价可以修改或删除吗？", "评价发布后可追加评价，但不支持修改或删除。"),

            // 2.5 秒杀活动
            new Faq("秒杀活动时间是什么时候？", "每日10:00、15:00、20:00三个时段进行秒杀活动，具体以首页公告为准。"),
            new Faq("秒杀抢购有什么限制？", "每个用户每场活动限购一件秒杀商品，先到先得。"),
            new Faq("秒杀成功后多久要支付？", "秒杀成功后需在15分钟内完成支付，超时订单自动取消释放库存。"),

            // 3.1 店铺管理
            new Faq("如何入驻平台？", "访问平台商家中心，点击“商家入驻”，提交营业执照、法人信息等资料，审核通过后即可开店。"),
            new Faq("入驻需要多长时间？", "资料提交后，平台将在1-3个工作日内完成审核。"),
            new Faq("如何修改店铺信息？", "登录商家后台 → 店铺管理 → 店铺设置，可修改营业时间、联系电话、店铺介绍等。"),
            new Faq("店铺营业时间可以临时调整吗？", "支持设置临时营业时间，在商家后台“店铺设置”中修改即可。"),

            // 3.2 商品与优惠券
            new Faq("如何上架商品？", "商家后台 → 商品管理 → 新增商品，填写名称、价格、库存、图片等后提交审核。"),
            new Faq("如何创建优惠券活动？", "商家后台 → 营销中心 → 优惠券管理 → 新建活动，设置类型（满减券/折扣券）、面额、门槛、数量。"),
            new Faq("如何参与平台秒杀活动？", "商家后台 → 营销中心 → 活动报名，选择符合条件的商品提交审核，审核通过后即可参与。"),

            // 3.3 订单与结算
            new Faq("如何查看订单？", "商家后台 → 订单管理，可查看全部订单、待处理订单、已完成订单。"),
            new Faq("如何确认订单？", "用户到店核销后，订单状态自动更新，无需手动确认。"),
            new Faq("结算周期是多久？", "订单完成后，结算款在T+7个工作日内打入商家绑定账户。"),
            new Faq("如何查看结算明细？", "商家后台 → 财务管理 → 结算记录，可查看每笔结算的订单明细和金额。"),
            new Faq("提现有手续费吗？", "平台提现不收取手续费。"),

            // 3.4 数据与运营
            new Faq("如何查看店铺数据？", "商家后台 → 数据中心，可查看访问量、订单数、销售额、转化率等核心指标。"),
            new Faq("如何回复用户评价？", "商家后台 → 评价管理，可查看用户评价并进行回复。"),
            new Faq("遇到恶意差评怎么办？", "可在评价管理页面点击“申诉”，平台运营人员审核后处理。")
    );

    private static final Map<String, ErrorInfo> ERROR_INFOS = Map.of(
            "系统繁忙，请稍后再试", new ErrorInfo("当前请求量过大", "稍后重试"),
            "优惠券已被抢完", new ErrorInfo("优惠券库存不足", "关注下次活动"),
            "已超出限购数量", new ErrorInfo("超过每人限购数量", "无法继续领取"),
            "订单已超时取消", new ErrorInfo("支付超时", "重新下单并尽快支付"),
            "账号存在异常", new ErrorInfo("登录环境异常", "联系客服处理")
    );

    @Tool(description = "从知识库检索常见问题答案；若找不到，返回NOT_FOUND")
    public String searchKnowledge(@ToolParam(description = "用户问题/关键词") String query) {
        if (query == null || query.isBlank()) {
            return "NOT_FOUND";
        }
        String q = normalize(query);
        List<String> tokens = tokens(q);

        List<ScoredFaq> scored = new ArrayList<>();
        for (Faq faq : FAQS) {
            int score = score(q, tokens, faq.q(), faq.a());
            if (score > 0) {
                scored.add(new ScoredFaq(faq, score));
            }
        }
        scored.sort(Comparator.comparingInt(ScoredFaq::score).reversed());
        if (scored.isEmpty() || scored.get(0).score() < 3) {
            return "NOT_FOUND";
        }

        int topN = Math.min(3, scored.size());
        StringBuilder sb = new StringBuilder();
        sb.append("FOUND\n");
        for (int i = 0; i < topN; i++) {
            Faq f = scored.get(i).faq();
            sb.append("- Q: ").append(f.q()).append("\n");
            sb.append("  A: ").append(f.a()).append("\n");
        }
        return sb.toString().trim();
    }

    @Tool(description = "解释常见错误提示；若未知，返回NOT_FOUND")
    public String explainError(@ToolParam(description = "错误提示原文") String errorText) {
        if (errorText == null || errorText.isBlank()) {
            return "NOT_FOUND";
        }
        String normalized = errorText.trim();
        for (Map.Entry<String, ErrorInfo> e : ERROR_INFOS.entrySet()) {
            if (normalized.contains(e.getKey())) {
                return "FOUND\n含义：" + e.getValue().meaning() + "\n解决方法：" + e.getValue().solution();
            }
        }
        return "NOT_FOUND";
    }

    @Tool(description = "返回人工客服联系方式与服务时间")
    public String getContact(@ToolParam(description = "用户类型：user/merchant（可空）", required = false) String userType) {
        String type = userType == null ? "" : userType.trim().toLowerCase(Locale.ROOT);
        Map<String, String> info = new LinkedHashMap<>();
        info.put("在线客服", "APP内“我的”→“联系客服”（服务时间：9:00-21:00）");
        info.put("客服热线", "400-xxx-xxxx（服务时间：9:00-18:00）");
        if ("merchant".equals(type) || "商家".equals(type)) {
            info.put("商家专线", "400-xxx-xxxx（商家专属通道）");
        }
        StringBuilder sb = new StringBuilder("CONTACT\n");
        info.forEach((k, v) -> sb.append(k).append("：").append(v).append("\n"));
        return sb.toString().trim();
    }

    private static int score(String q, List<String> tokens, String question, String answer) {
        String qq = normalize(question);
        String aa = normalize(answer);
        int s = 0;
        if (qq.contains(q)) s += 6;
        if (aa.contains(q)) s += 3;
        for (String t : tokens) {
            if (t.length() < 2) continue;
            if (qq.contains(t)) s += 2;
            else if (aa.contains(t)) s += 1;
        }
        return s;
    }

    private static List<String> tokens(String q) {
        String[] parts = TOKEN_SPLIT.split(q);
        Set<String> out = new LinkedHashSet<>();
        for (String p : parts) {
            if (p == null) continue;
            String t = p.trim();
            if (t.isEmpty()) continue;
            out.add(t);
            if (containsHan(t) && t.length() > 2) {
                for (int i = 0; i < t.length() - 1; i++) {
                    out.add(t.substring(i, i + 2));
                }
            }
        }
        return List.copyOf(out);
    }

    private static boolean containsHan(String value) {
        return value.codePoints()
                .anyMatch(codePoint -> Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN);
    }

    private static String normalize(String s) {
        return s.trim().toLowerCase(Locale.ROOT);
    }

    private record Faq(String q, String a) {}
    private record ErrorInfo(String meaning, String solution) {}
    private record ScoredFaq(Faq faq, int score) {}
}

