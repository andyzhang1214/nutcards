package com.nutcards.admin.service;

import com.nutcards.admin.entity.CardProduct;
import com.nutcards.admin.entity.Coupon;
import com.nutcards.admin.entity.ShareRecord;
import com.nutcards.admin.repository.ShareRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * 生成黑金风格的卡券分享图片（JPG，保存到本地 share-images 目录），并写入发送记录。
 * 无外部依赖：使用 JDK Graphics2D 绘制，支持中文（自动探测系统字体）。
 */
@Service
@RequiredArgsConstructor
public class ShareImageService {

    private final CardProductService cardProductService;
    private final CouponService couponService;
    private final ShareRecordRepository recordRepository;
    private final AuditService auditService;

    @Value("${share.image-dir:./share-images}")
    private String imageDir;

    @Value("${share.base-url:http://localhost:8080}")
    private String baseUrl;

    private static final int W = 750;
    private static final int H = 1160;
    private static final Color GOLD = new Color(0xD4AF37);
    private static final Color GOLD_BRIGHT = new Color(0xFFD700); // 亮金色（卡/券名）
    private static final Color GOLD_SOFT = new Color(0xE8C766);
    private static final Color BG = new Color(0x050507);
    private static final Color CARD = new Color(0x0C0C10);
    private static final Color GRAY = new Color(0x8A8F98);
    private static final Color WHITE = new Color(0xF2F2F4);

    /** 生成图片 + 写发送记录，返回 {imageUrl, shareUrl} */
    public Map<String, Object> generate(String type, Long id, String operator) throws IOException {
        File dir = new File(imageDir);
        if (!dir.exists()) dir.mkdirs();

        String name;
        BufferedImage img;
        String shareUrl;
        if ("card".equalsIgnoreCase(type)) {
            CardProduct p = cardProductService.get(id);
            name = p.getName();
            img = drawCard(p);
            shareUrl = baseUrl + "/share/card/" + id;
        } else {
            Coupon c = couponService.get(id);
            name = c.getName();
            img = drawCoupon(c);
            shareUrl = baseUrl + "/share/coupon/" + id;
        }

        String fileName = type.toLowerCase() + "_" + id + "_" + System.currentTimeMillis() + ".jpg";
        File out = new File(dir, fileName);
        ImageIO.write(img, "jpg", out);

        ShareRecord rec = new ShareRecord();
        rec.setType(type.toUpperCase());
        rec.setTargetId(id);
        rec.setTargetName(name);
        rec.setChannel("IMAGE");
        rec.setShareUrl(shareUrl);
        rec.setImagePath("/share-images/" + fileName);
        rec.setOperator(operator);
        recordRepository.save(rec);
        auditService.record(operator, "SHARE_IMAGE", type + "#" + id, "生成分享图片 " + fileName);

        Map<String, Object> r = new HashMap<>();
        r.put("imageUrl", rec.getImagePath());
        r.put("shareUrl", shareUrl);
        r.put("fileName", fileName);
        return r;
    }

    /** 记录“复制链接”分享行为（不生成图片） */
    public ShareRecord recordLink(String type, Long id, String operator) {
        String name;
        String shareUrl;
        if ("card".equalsIgnoreCase(type)) {
            CardProduct p = cardProductService.get(id);
            name = p.getName();
            shareUrl = baseUrl + "/share/card/" + id;
        } else {
            Coupon c = couponService.get(id);
            name = c.getName();
            shareUrl = baseUrl + "/share/coupon/" + id;
        }
        ShareRecord rec = new ShareRecord();
        rec.setType(type.toUpperCase());
        rec.setTargetId(id);
        rec.setTargetName(name);
        rec.setChannel("LINK");
        rec.setShareUrl(shareUrl);
        rec.setOperator(operator);
        recordRepository.save(rec);
        return rec;
    }

    // ---------------- 绘制 ----------------

    private BufferedImage drawCard(CardProduct p) {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        setup(g);
        base(g);
        // 亮金色放大卡名 + 金色粒子光带（保留装饰，去掉大金额）
        g.setColor(GOLD_BRIGHT);
        drawCentered(g, p.getName(), font(Font.BOLD, 96), 310);
        goldBand(g, 400, 430);
        rows(g, new String[][]{
                {"有效期", p.getValidDays() > 0 ? "有效期 " + p.getValidDays() + " 天" : "长期有效"},
                {"可用次数", p.getTimes() + " 次"},
                {"使用方式", "到店出示本卡核销"}
        }, 500);
        tip(g, "到店出示本卡即可核销使用 · 示例钓场");
        g.dispose();
        return img;
    }

    private BufferedImage drawCoupon(Coupon c) {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        setup(g);
        base(g);
        // 亮金色放大券名 + 金色粒子光带（保留装饰，去掉面额）
        g.setColor(GOLD_BRIGHT);
        drawCentered(g, c.getName(), font(Font.BOLD, 88), 310);
        goldBand(g, 400, 430);
        String typeLabel = ("CARD".equals(c.getType()) || c.getGrantTimes() > 0)
                ? "兑换后获得 " + Math.max(c.getGrantTimes(), 1) + " 次"
                : "到小程序「我的-卡券兑换」输入券码领取";
        rows(g, new String[][]{
                {"有效期", c.getExpireAt() != null ? "有效期至 " + c.getExpireAt() : "长期有效"},
                {"券码", c.getCode()},
                {"领取方式", typeLabel}
        }, 520);
        tip(g, "数量有限先到先得 · 示例钓场");
        g.dispose();
        return img;
    }

    /** 兑换码只显示后四位，中间用 **** 隐藏 */
    private String maskCode(String code) {
        if (code == null || code.length() <= 4) return code;
        return code.substring(0, code.length() - 4).replaceAll(".", "*") + code.substring(code.length() - 4);
    }

    /** 基础黑金卡片：页面背景 + 圆角卡片 + 金边 */
    private void base(Graphics2D g) {
        g.setColor(BG);
        g.fillRect(0, 0, W, H);
        g.setColor(CARD);
        g.fill(new RoundRectangle2D.Float(36, 40, W - 72, H - 80, 44, 44));
        g.setColor(new Color(0xD4AF37, true));
        g.setStroke(new BasicStroke(3));
        g.draw(new RoundRectangle2D.Float(36, 40, W - 72, H - 80, 44, 44));
        // 顶部品牌区
        drawTracked(g, "示例钓场", font(Font.BOLD, 30), GOLD, 58, 120, 10);
        g.setColor(new Color(212, 175, 55, 90));
        g.fillRoundRect(310, 148, 130, 4, 4, 4);
    }

    /** 类型标签 + 卡名（可指定位置与字号） */
    private void head(Graphics2D g, String type, String name, int tagY, int nameBaseline, int nameSize) {
        int tw = textWidth(font(Font.BOLD, 34), type) + 56;
        int tx = (W - tw) / 2, th = 62;
        g.setColor(new Color(212, 175, 55, 36));
        g.fillRoundRect(tx, tagY, tw, th, th, th);
        g.setColor(new Color(212, 175, 55, 220));
        g.setStroke(new BasicStroke(2));
        g.drawRoundRect(tx, tagY, tw, th, th, th);
        g.setColor(GOLD);
        drawCentered(g, type, font(Font.BOLD, 34), tagY + 44);
        drawCentered(g, name, font(Font.BOLD, nameSize), nameBaseline);
    }

    /** 金色粒子光带：曲线 + 沿线粒子 */
    private void goldBand(Graphics2D g, int y1, int y2) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        LinearGradientPaint gp = new LinearGradientPaint(
                new Point2D.Float(60, y1), new Point2D.Float(W - 60, y1),
                new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(212, 175, 55, 0), new Color(255, 245, 204), new Color(212, 175, 55, 0)});
        g.setPaint(gp);
        g.setStroke(new BasicStroke(5));
        g.draw(new QuadCurve2D.Float(40, y1, W / 2f, y1 - 46, W - 40, y1));
        g.setStroke(new BasicStroke(2));
        g.draw(new QuadCurve2D.Float(40, y2, W / 2f, y2 + 40, W - 40, y2));
        // 粒子
        Random rnd = new Random(42);
        for (int i = 0; i < 22; i++) {
            float x = 60 + rnd.nextInt(W - 120);
            float y = y1 - 40 + rnd.nextInt(90);
            int rad = 2 + rnd.nextInt(3);
            g.setColor(new Color(255, 245, 204, 150 + rnd.nextInt(105)));
            g.fillOval((int) x, (int) y, rad * 2, rad * 2);
        }
    }

    /** 大号金色金额/面额 */
    private void bigText(Graphics2D g, String text, int size, int y, int midY) {
        drawCentered(g, text, font(Font.BOLD, size), y);
    }

    /** 信息行（键灰左对齐，值在键右侧自动换行） */
    private void rows(Graphics2D g, String[][] rows, int startY) {
        int labelSize = 30;
        int valueSize = 30;
        int labelX = 90;
        int rightPad = 90;
        int lineGap = 10;
        int sectionGap = 38;

        Font labelFont = font(Font.PLAIN, labelSize);
        Font valueFont = font(Font.BOLD, valueSize);
        g.setFont(labelFont);
        int labelW = 0;
        for (String[] row : rows) {
            int w = g.getFontMetrics().stringWidth(row[0]);
            if (w > labelW) labelW = w;
        }
        int valueX = labelX + labelW + 36;
        int maxValueW = W - valueX - rightPad;

        int y = startY;
        for (String[] row : rows) {
            // 标签
            g.setColor(GRAY);
            g.setFont(labelFont);
            g.drawString(row[0], labelX, y);

            // 值：自动换行
            g.setColor(WHITE);
            g.setFont(valueFont);
            java.util.List<String> lines = wrapLines(g.getFontMetrics(), row[1], maxValueW);
            int lineH = g.getFontMetrics().getHeight();
            int cy = y;
            for (String line : lines) {
                g.drawString(line, valueX, cy);
                cy += lineH + lineGap;
            }
            int blockBottom = cy - lineGap + 14;

            // 金色虚线
            g.setColor(new Color(212, 175, 55, 60));
            g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[]{6, 6}, 0));
            g.drawLine(labelX, blockBottom, W - rightPad, blockBottom);
            g.setStroke(new BasicStroke(1));

            y = blockBottom + sectionGap;
        }
    }

    /** 按最大宽度折行（优先按字符边界） */
    private java.util.List<String> wrapLines(FontMetrics fm, String text, int maxWidth) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        if (text == null || text.isEmpty()) {
            lines.add("");
            return lines;
        }
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                lines.add(line.toString());
                line.setLength(0);
                continue;
            }
            line.append(c);
            if (fm.stringWidth(line.toString()) > maxWidth) {
                // 回退一个字符
                line.deleteCharAt(line.length() - 1);
                lines.add(line.toString());
                line.setLength(0);
                line.append(c);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        if (lines.isEmpty()) lines.add(text);
        return lines;
    }

    /** 底部提示 */
    private void tip(Graphics2D g, String text) {
        g.setColor(new Color(212, 175, 55, 180));
        g.setFont(font(Font.PLAIN, 26));
        drawCentered(g, text, font(Font.PLAIN, 26), H - 120);
    }

    // ---------------- 工具 ----------------

    private void setup(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    /** 中文可用字体探测 */
    private Font font(int style, int size) {
        String[] candidates = {"PingFang SC", "Hiragino Sans GB", "Heiti SC", "Microsoft YaHei", "SimHei", "Noto Sans CJK SC"};
        for (String n : candidates) {
            Font f = new Font(n, style, size);
            if (f.canDisplay('猛')) return f;
        }
        return new Font(Font.SANS_SERIF, style, size);
    }

    /** 居中绘制 */
    private void drawCentered(Graphics2D g, String text, Font f, int baselineY) {
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        int x = (W - fm.stringWidth(text)) / 2;
        g.drawString(text, x, baselineY);
    }

    /** 带字距的绘制（品牌名） */
    private void drawTracked(Graphics2D g, String text, Font f, Color c, int cx, int baselineY, int tracking) {
        g.setFont(f);
        g.setColor(c);
        FontMetrics fm = g.getFontMetrics();
        int total = fm.stringWidth(text) + tracking * (text.length() - 1);
        int x = (W - total) / 2;
        for (char ch : text.toCharArray()) {
            g.drawString(String.valueOf(ch), x, baselineY);
            x += fm.charWidth(ch) + tracking;
        }
    }

    private int textWidth(Font f, String s) {
        BufferedImage tmp = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D tg = tmp.createGraphics();
        tg.setFont(f);
        int w = tg.getFontMetrics().stringWidth(s);
        tg.dispose();
        return w;
    }

    private String yuan(int fen) {
        return String.format("%.2f", fen / 100.0);
    }

    private String couponDesc(Coupon c) {
        if ("DISCOUNT".equals(c.getType())) {
            double zhe = c.getDiscountValue() / 10.0;
            return (zhe == Math.floor(zhe) ? (int) zhe : zhe) + "折";
        }
        if ("CASH".equals(c.getType())) {
            return "立减 " + yuan(c.getDiscountValue()) + " 元";
        }
        String t = c.getThreshold() > 0 ? "满" + yuan(c.getThreshold()) + "元" : "无门槛";
        return t + "减 " + yuan(c.getDiscountValue()) + " 元";
    }
}
