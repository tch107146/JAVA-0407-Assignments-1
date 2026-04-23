import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * 電腦視覺身高測量工具 - 澎科大資工系 Java 作業版
 * 修正版：回歸使用者手動選定水平線與人物腳底投影，解決身高暴衝問題。
 */
public class JAVA_0407_Assignments_1 extends JFrame {

    // 請確認這裡是你的照片資料夾絕對路徑
    private final String BASE_PATH = "C:\\Users\\tsaic\\OneDrive\\Documents\\大學作業\\Java\\JAVA-0407-Assignments-1\\";
    
    private JComboBox<String> imageSelector;
    private JLabel instructionLabel;
    private JTextArea resultArea;
    private ImagePanel imagePanel;
    
    private BufferedImage currentImage;
    private Point2D.Double[] clickedPoints;
    private int clickCount = 0;
    private int maxClicks = 0;
    private boolean isStationMode = false;
    
    private final double REF_HEIGHT = 180.0; // 基準人物(Just do it)預設身高

    // 如月車站模式提示 (4個點)
    private final String[] stationPrompts = {
        "1. 請點擊【左側鐵軌】近端 (畫面下方)",
        "2. 請點擊【左側鐵軌】遠端 (畫面上方)",
        "3. 請點擊【右側鐵軌】近端 (畫面下方)",
        "4. 請點擊【右側鐵軌】遠端 (畫面上方)",
        "點擊完成，計算中..."
    };
    
    // 身高測量模式提示 (6個點：回歸你最初要求的直覺點法)
    private final String[] heightPrompts = {
        "1. 請點擊【水平線 / 視平線】左側任意一點",
        "2. 請點擊【水平線 / 視平線】右側任意一點",
        "3. 請點擊【基準人物 (Just do it)】頭頂",
        "4. 請點擊【基準人物 (Just do it)】腳底 (※投影關鍵)",
        "5. 請點擊【被測人物】頭頂",
        "6. 請點擊【被測人物】腳底 (※投影關鍵)",
        "點擊完成，計算中..."
    };

    public JAVA_0407_Assignments_1() {
        setTitle("Java 影像測量工具 - 腳底投影精準版");
        setSize(1200, 850);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        JPanel topPanel = new JPanel();
        String[] images = {"如月車站.png", "pic1.jpg", "pic2.jpg", "pic3.jpg", "pic4.jpg"};
        imageSelector = new JComboBox<>(images);
        JButton loadButton = new JButton("載入圖片");
        JButton resetButton = new JButton("重新點選");
        
        instructionLabel = new JLabel("請選擇圖片並載入");
        instructionLabel.setFont(new Font("微軟正黑體", Font.BOLD, 16));
        instructionLabel.setForeground(Color.BLUE);

        topPanel.add(new JLabel("選擇照片: "));
        topPanel.add(imageSelector);
        topPanel.add(loadButton);
        topPanel.add(resetButton);
        topPanel.add(Box.createHorizontalStrut(20));
        topPanel.add(instructionLabel);
        
        add(topPanel, BorderLayout.NORTH);

        imagePanel = new ImagePanel();
        add(imagePanel, BorderLayout.CENTER);

        resultArea = new JTextArea(8, 50);
        resultArea.setFont(new Font("微軟正黑體", Font.PLAIN, 14));
        resultArea.setEditable(false);
        JScrollPane scrollPane = new JScrollPane(resultArea);
        add(scrollPane, BorderLayout.SOUTH);

        loadButton.addActionListener(e -> loadImage((String) imageSelector.getSelectedItem()));
        resetButton.addActionListener(e -> resetClicks());

        loadImage(images[0]);
    }

    private void loadImage(String filename) {
        try {
            String fullPath = BASE_PATH + filename;
            File file = new File(fullPath);
            
            if (!file.exists()) {
                JOptionPane.showMessageDialog(this, "找不到檔案，請確認路徑：\n" + fullPath, "錯誤", JOptionPane.ERROR_MESSAGE);
                return;
            }
            currentImage = ImageIO.read(file);
            isStationMode = filename.contains("如月車站");
            // 【修正】：車站 4 個點，身高 6 個點
            maxClicks = isStationMode ? 4 : 6; 
            resetClicks();
            resultArea.setText("成功讀取：" + filename + "\n");
        } catch (IOException ex) {
            resultArea.append("發生錯誤: " + ex.getMessage() + "\n");
        }
    }

    private void resetClicks() {
        clickedPoints = new Point2D.Double[maxClicks];
        clickCount = 0;
        updateInstruction();
        imagePanel.repaint();
    }

    private void updateInstruction() {
        if (currentImage == null) return;
        if (clickCount < maxClicks) {
            instructionLabel.setText(isStationMode ? stationPrompts[clickCount] : heightPrompts[clickCount]);
        } else {
            instructionLabel.setText("計算結果如下：");
            calculateResult();
        }
    }

    private void calculateResult() {
        if (isStationMode) {
            double widthBottom = Math.abs(clickedPoints[0].x - clickedPoints[2].x);
            double widthTop = Math.abs(clickedPoints[1].x - clickedPoints[3].x);
            Point2D.Double vp = getIntersection(clickedPoints[0], clickedPoints[1], clickedPoints[2], clickedPoints[3]);
            
            resultArea.append(String.format("軌道近端寬度：%.1f px, 遠端寬度：%.1f px\n", widthBottom, widthTop));
            
            if (vp != null && widthTop < widthBottom) {
                resultArea.append(String.format("分析：軌道隨距離變遠而視覺上變窄，並交會於消失點 (X: %.1f, Y: %.1f)\n", vp.x, vp.y));
                resultArea.append("輸出：照片中的透視關係符合Pinhole Camera Model 的物理法則，此爲現實三維空間的投影，破解了異世界的傳説。\n");
            } else {
                resultArea.append("輸出：無法求出消失點或透視比例錯誤。\n");
            }
            resultArea.append("--------------------------------------------------\n");
            
        } else {
            // 【修正】：直接取用你點擊的第 1、2 點作為水平線，不再瞎算
            Point2D.Double hP1 = clickedPoints[0];
            Point2D.Double hP2 = clickedPoints[1];
            Point2D.Double refTop = clickedPoints[2];
            Point2D.Double refBottom = clickedPoints[3];
            Point2D.Double targetTop = clickedPoints[4];
            Point2D.Double targetBottom = clickedPoints[5];
            
            double estHeight = measureHeight(refTop, refBottom, REF_HEIGHT, targetTop, targetBottom, hP1, hP2);
            
            if (estHeight > 0) {
                resultArea.append(String.format("-> 手動設定之水平線高度約為 Y: %.1f\n", (hP1.y + hP2.y) / 2));
                resultArea.append(String.format("-> 基準人物身高: %.1f cm\n", REF_HEIGHT));
                resultArea.append(String.format("-> 目標學生估算身高: %.1f cm\n", estHeight));
                resultArea.append("--------------------------------------------------\n");
            } else {
                resultArea.append("錯誤：投影計算失敗，可能是兩人的腳底連線與水平線平行，無法產生交點。\n");
            }
        }
    }

    // =========================================
    // 核心數學模組 (基於腳底連線與消失點投影)
    // =========================================
    public static Point2D.Double getIntersection(Point2D.Double p1, Point2D.Double p2, Point2D.Double p3, Point2D.Double p4) {
        double A1 = p2.y - p1.y, B1 = p1.x - p2.x, C1 = A1 * p1.x + B1 * p1.y;
        double A2 = p4.y - p3.y, B2 = p3.x - p4.x, C2 = A2 * p3.x + B2 * p3.y;
        double det = A1 * B2 - A2 * B1;
        if (Math.abs(det) < 1e-6) return null;
        return new Point2D.Double((B2 * C1 - B1 * C2) / det, (A1 * C2 - A2 * C1) / det);
    }

    public static double getDistance(Point2D.Double p1, Point2D.Double p2) {
        return Math.sqrt(Math.pow(p1.x - p2.x, 2) + Math.pow(p1.y - p2.y, 2));
    }

    public static double measureHeight(Point2D.Double refTop, Point2D.Double refBottom, double refHeight,
                                       Point2D.Double targetTop, Point2D.Double targetBottom,
                                       Point2D.Double hP1, Point2D.Double hP2) {
        // 核心邏輯：找出兩人「腳底連線」與「水平線」的交點 (即地面消失點)
        Point2D.Double vP = getIntersection(refBottom, targetBottom, hP1, hP2);
        if (vP == null) return -1;
        
        // 將基準人物的身高，透過消失點投影到目標人物所在的位置
        Point2D.Double tTop = getIntersection(vP, refTop, targetTop, targetBottom);
        if (tTop == null) return -1;
        
        // 依照投影後的像素比例，換算真實身高
        return refHeight * (getDistance(targetTop, targetBottom) / getDistance(tTop, targetBottom));
    }

    // =========================================
    // 畫布與滑鼠事件
    // =========================================
    private class ImagePanel extends JPanel {
        private double scale = 1.0;
        private double offX = 0, offY = 0;

        public ImagePanel() {
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (currentImage == null || clickCount >= maxClicks) return;
                    double ox = (e.getX() - offX) / scale;
                    double oy = (e.getY() - offY) / scale;
                    if (ox >= 0 && ox <= currentImage.getWidth() && oy >= 0 && oy <= currentImage.getHeight()) {
                        clickedPoints[clickCount++] = new Point2D.Double(ox, oy);
                        repaint();
                        updateInstruction();
                    }
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (currentImage != null) {
                Graphics2D g2d = (Graphics2D) g;
                java.awt.geom.AffineTransform originalTransform = g2d.getTransform();

                scale = Math.min((double)getWidth()/currentImage.getWidth(), (double)getHeight()/currentImage.getHeight());
                offX = (getWidth() - currentImage.getWidth()*scale)/2;
                offY = (getHeight() - currentImage.getHeight()*scale)/2;
                
                g2d.translate(offX, offY); 
                g2d.scale(scale, scale);
                g2d.drawImage(currentImage, 0, 0, null);
                
                g2d.setTransform(originalTransform);
                g2d.setColor(Color.RED);
                for (int i = 0; i < clickCount; i++) {
                    int dx = (int)(clickedPoints[i].x*scale + offX);
                    int dy = (int)(clickedPoints[i].y*scale + offY);
                    g2d.fillOval(dx-5, dy-5, 10, 10);
                    g2d.setFont(new Font("Arial", Font.BOLD, 16));
                    g2d.drawString(String.valueOf(i+1), dx+10, dy-10);
                }
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new JAVA_0407_Assignments_1().setVisible(true));
    }
}