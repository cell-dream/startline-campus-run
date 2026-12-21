package com.startline.api.service;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 滑块拼图验证码服务：生成背景图缺口与拼图块，目标横坐标只保存在服务端内存中。
 * 验证码一次性使用、5 分钟过期，允许多少像素误差由 TOLERANCE 控制。
 */
public class CaptchaService {

    public enum Result {
        OK,
        EXPIRED,
        INVALID,
        WRONG
    }

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<String, CaptchaEntry> CAPTCHAS = new ConcurrentHashMap<>();
    private static final long CAPTCHA_TTL_MS = 5 * 60 * 1000L;
    private static final int BG_WIDTH = 300;
    private static final int BG_HEIGHT = 160;
    private static final int PIECE_SIZE = 46;
    private static final int MAX_PIECE_X = BG_WIDTH - PIECE_SIZE;
    private static final int MIN_TARGET_X = 80;
    private static final int TOLERANCE = 5;

    private record CaptchaEntry(int targetX, long expireAt) {
    }

    public Map<String, Object> create() {
        long now = System.currentTimeMillis();
        CAPTCHAS.entrySet().removeIf(entry -> entry.getValue().expireAt() < now);

        int targetX = MIN_TARGET_X + RANDOM.nextInt(MAX_PIECE_X - MIN_TARGET_X - 24 + 1);
        int pieceY = 24 + RANDOM.nextInt(60);
        String key = UUID.randomUUID().toString().replace("-", "");
        CAPTCHAS.put(key, new CaptchaEntry(targetX, now + CAPTCHA_TTL_MS));

        BufferedImage background = drawBackground();
        BufferedImage bgWithHole = copyImage(background);
        BufferedImage piece = cutPiece(background, targetX, pieceY);
        punchHole(bgWithHole, targetX, pieceY);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("captchaKey", key);
        data.put("bgImage", "data:image/png;base64," + encodePng(bgWithHole));
        data.put("pieceImage", "data:image/png;base64," + encodePng(piece));
        data.put("bgWidth", BG_WIDTH);
        data.put("bgHeight", BG_HEIGHT);
        data.put("pieceSize", PIECE_SIZE);
        data.put("pieceY", pieceY);
        return data;
    }

    /**
     * 校验并消耗验证码。只要 key 存在，无论成功失败都只允许使用一次。
     */
    public Result verifyAndConsume(String captchaKey, Integer captchaX) {
        if (captchaKey == null || captchaKey.isBlank()) {
            return Result.EXPIRED;
        }
        CaptchaEntry entry = CAPTCHAS.remove(captchaKey.trim());
        if (entry == null || entry.expireAt() < System.currentTimeMillis()) {
            return Result.EXPIRED;
        }
        if (captchaX == null || captchaX < 0 || captchaX > MAX_PIECE_X) {
            return Result.INVALID;
        }
        if (Math.abs(captchaX - entry.targetX()) > TOLERANCE) {
            return Result.WRONG;
        }
        return Result.OK;
    }

    private BufferedImage drawBackground() {
        BufferedImage image = new BufferedImage(BG_WIDTH, BG_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, new Color(15, 118, 110), BG_WIDTH, BG_HEIGHT,
                    new Color(59, 130, 246)));
            g.fillRect(0, 0, BG_WIDTH, BG_HEIGHT);
            for (int i = 0; i < 14; i++) {
                g.setColor(new Color(255, 255, 255, 18 + RANDOM.nextInt(38)));
                int size = 18 + RANDOM.nextInt(64);
                int x = RANDOM.nextInt(BG_WIDTH) - size / 2;
                int y = RANDOM.nextInt(BG_HEIGHT) - size / 2;
                if (RANDOM.nextBoolean()) {
                    g.fillOval(x, y, size, size);
                } else {
                    g.fillRoundRect(x, y, size + 18, Math.max(12, size / 2), 12, 12);
                }
            }
            g.setStroke(new BasicStroke(2f));
            for (int i = 0; i < 6; i++) {
                g.setColor(new Color(255, 255, 255, 30 + RANDOM.nextInt(40)));
                int x1 = RANDOM.nextInt(BG_WIDTH);
                int y1 = RANDOM.nextInt(BG_HEIGHT);
                g.drawLine(x1, y1, x1 + RANDOM.nextInt(160) - 80, y1 + RANDOM.nextInt(100) - 50);
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    private BufferedImage copyImage(BufferedImage source) {
        BufferedImage copy = new BufferedImage(source.getWidth(), source.getHeight(), source.getType());
        Graphics2D g = copy.createGraphics();
        try {
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }
        return copy;
    }

    private BufferedImage cutPiece(BufferedImage background, int targetX, int pieceY) {
        BufferedImage piece = new BufferedImage(PIECE_SIZE, PIECE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = piece.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Shape shape = pieceShape();
            g.setClip(shape);
            g.drawImage(background, -targetX, -pieceY, null);
            g.setClip(null);
            g.setColor(new Color(255, 255, 255, 230));
            g.setStroke(new BasicStroke(1.6f));
            g.draw(shape);
        } finally {
            g.dispose();
        }
        return piece;
    }

    private void punchHole(BufferedImage background, int targetX, int pieceY) {
        Graphics2D g = background.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
            Shape shape = translatedPieceShape(targetX, pieceY);
            g.setColor(new Color(15, 23, 42, 105));
            g.fill(shape);
            g.setColor(new Color(255, 255, 255, 180));
            g.setStroke(new BasicStroke(1.4f));
            g.draw(shape);
        } finally {
            g.dispose();
        }
    }

    private Shape pieceShape() {
        Area area = new Area(new RoundRectangle2D.Double(8, 8, 30, 30, 6, 6));
        area.add(new Area(new Ellipse2D.Double(16, 2, 14, 14)));
        area.add(new Area(new Ellipse2D.Double(31, 16, 14, 14)));
        area.subtract(new Area(new Ellipse2D.Double(1, 16, 14, 14)));
        area.subtract(new Area(new Ellipse2D.Double(16, 31, 14, 14)));
        return area;
    }

    private Shape translatedPieceShape(int dx, int dy) {
        Area area = new Area(pieceShape());
        area.transform(AffineTransform.getTranslateInstance(dx, dy));
        return area;
    }

    private String encodePng(BufferedImage image) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("验证码生成失败", e);
        }
    }
}
