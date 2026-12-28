package shop;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;


final class Theme {
    static final Color NAVY=new Color(0x102B35), INK=new Color(0x142F3B), MUTED=new Color(0x58717D),
        GREEN=new Color(0x087963), MINT=new Color(0x7BF0CB), BG=new Color(0xF3F6F8), LINE=new Color(0xE0E8EC);
    static void install(){
        try {UIManager.setLookAndFeel("com.formdev.flatlaf.FlatLightLaf");}
        catch(Exception ex){throw new IllegalStateException("Cần FlatLaf. Chạy ./run.sh",ex);}
        UIManager.put("defaultFont",new javax.swing.plaf.FontUIResource("Helvetica Neue",Font.PLAIN,14));
        for(String k:new String[]{"Button.arc","Component.arc","TextComponent.arc","ComboBox.arc"})UIManager.put(k,12);
        UIManager.put("Component.focusWidth",1);
        UIManager.put("Component.focusColor",GREEN);
        UIManager.put("Component.focusedBorderColor",GREEN);
        UIManager.put("Button.margin",new Insets(8,13,8,13));
        UIManager.put("TextField.margin",new Insets(8,10,8,10));
        UIManager.put("PasswordField.margin",new Insets(8,10,8,10));
        UIManager.put("ComboBox.padding",new Insets(8,10,8,10));
        UIManager.put("Label.foreground",INK);
        UIManager.put("Panel.background",BG);
        UIManager.put("Table.foreground",INK);
        UIManager.put("Table.gridColor",LINE);
        UIManager.put("Table.showHorizontalLines",true);
        UIManager.put("TableHeader.background",new Color(0xE7EFF2));
        UIManager.put("TableHeader.foreground",MUTED);
        UIManager.put("TableHeader.height",42);
        UIManager.put("TableHeader.separatorColor",LINE);
        UIManager.put("TableHeader.cellMargins",new Insets(4,10,4,10));
        UIManager.put("TabbedPane.underlineColor",GREEN);
        UIManager.put("TabbedPane.selectedForeground",GREEN);
        UIManager.put("TabbedPane.tabHeight",42);
        UIManager.put("ScrollPane.border",BorderFactory.createLineBorder(LINE));
        UIManager.put("OptionPane.okButtonText","Xác nhận");
        UIManager.put("OptionPane.cancelButtonText","Hủy");
    }
    static JLabel text(String s,int size,Color color,boolean bold){
        JLabel t=new JLabel(s);
        t.setFont(t.getFont().deriveFont(bold?Font.BOLD:Font.PLAIN,(float)size));
        t.setForeground(color);
        return t;
    }
    static void primary(JButton b){
        b.setBackground(GREEN);b.setForeground(Color.WHITE);
        b.setFont(b.getFont().deriveFont(Font.BOLD));
    }
    static JPanel box(Color bg,int arc){
        JPanel p=new JPanel(){
            protected void paintComponent(Graphics g){
                Graphics2D x=(Graphics2D)g.create();
                x.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                x.setColor(getBackground());x.fillRoundRect(0,0,getWidth(),getHeight(),arc,arc);x.dispose();
            }
        };
        p.setOpaque(false);p.setBackground(bg);return p;
    }
    static JLabel brand(){
        var title=text("Ledger",26,Color.WHITE,true);
        title.setIcon(new Icon(){
            public int getIconWidth(){return 42;}
            public int getIconHeight(){return 34;}
            public void paintIcon(Component c,Graphics g,int x,int y){
                var a=(Graphics2D)g.create();
                a.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                a.setColor(MINT);
                for(int i=0;i<3;i++)a.fillRoundRect(x+i*11,y+18-8*i,8,14+8*i,6,6);
                a.dispose();
            }
        });
        return title;
    }
    static JPanel cover(){
        JPanel p=new JPanel(new GridBagLayout()){
            protected void paintComponent(Graphics g){
                super.paintComponent(g);
                var a=(Graphics2D)g.create();
                a.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                int w=getWidth(),h=getHeight();
                a.setPaint(new GradientPaint(0,0,NAVY,w,h,new Color(0x075D56)));
                a.fillRect(0,0,w,h);
                a.setColor(new Color(105,245,200,58));
                for(int i=0;i<28;i++)a.drawOval(-w/2+i*12,h*2/3+i*4,w+120,w+40);
                a.dispose();
            }
        };
        var body=new JPanel(new GridLayout(0,1,0,4));body.setOpaque(false);
        body.add(brand());body.add(new JLabel(" "));
        body.add(text("Quản lý bán hàng",32,Color.WHITE,true));
        body.add(text("và hoàn tiền",32,MINT,true));
        body.add(text("Giao dịch  /  Đối soát  /  Kiểm toán",16,new Color(0xD2F0EB),false));
        p.add(body);return p;
    }
    static void table(JTable table){
        table.setRowHeight(43);
        table.addComponentListener(new java.awt.event.ComponentAdapter(){
            public void componentResized(java.awt.event.ComponentEvent e){
                if(table.getParent() instanceof JViewport view){
                    int minimum=0;
                    for(int i=0;i<table.getColumnCount();i++)minimum+=table.getColumnModel().getColumn(i).getMinWidth();
                    int mode=view.getWidth()<minimum?JTable.AUTO_RESIZE_OFF:JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS;
                    if(mode!=table.getAutoResizeMode())table.setAutoResizeMode(mode);
                }
            }
        });
        table.setSelectionBackground(new Color(0xD6F4ED));
        table.setSelectionForeground(INK);
        table.getTableHeader().setFont(table.getFont().deriveFont(Font.BOLD,13f));
        table.setDefaultRenderer(Object.class,new DefaultTableCellRenderer(){
            public Component getTableCellRendererComponent(JTable t,Object v,boolean sel,boolean focus,int row,int col){
                super.getTableCellRendererComponent(t,v,sel,false,row,col);
                setBorder(new EmptyBorder(0,10,0,6));
                String val=String.valueOf(v);
                setToolTipText(val);
                setForeground(INK);
                setFont(t.getFont());
                String name=t.getColumnName(col);
                if(name.startsWith("Trạng thái")||name.equals("Trước")||name.equals("Sau")||name.equals("Đối chiếu")||name.equals("Kinh doanh")){
                    Color mark=switch(val){
                        case "Đã chi","Đã xác nhận","Đang bán","OK" -> GREEN;
                        case "Từ chối","Ngừng bán","EXTRA","MISSING" -> new Color(0xB73D3B);
                        case "Nháp","" -> MUTED;
                        default -> new Color(0xA15A06);
                    };
                    setForeground(mark);setFont(t.getFont().deriveFont(Font.BOLD,13f));
                    if(!val.isBlank())setText("●  "+val);
                }
                return this;
            }
        });
        for(int i=0;i<table.getColumnCount();i++){
            var c=table.getColumnModel().getColumn(i);
            int width=switch(table.getColumnName(i)){
                case "Đơn","Mã KH","Mã SP","Sự kiện","Mã hoàn" -> 72;
                case "Trạng thái" -> 132;
                case "Khách hàng" -> 130;
                case "Mã GD" -> 177;
                case "Thời gian VN","Kiểm tra lúc","Lý do" -> 172;
                case "Tài khoản","Nguồn quyền","Người tạo","Người duyệt","Người chi","Đối tượng" -> 156;
                default -> 103;
            };
            c.setPreferredWidth(width);c.setMinWidth(width-6);
        }
    }
    static JPanel navigation(JTabbedPane tabs,String role,String user,JLabel title){
        JPanel side=new JPanel(new BorderLayout());
        side.setBackground(NAVY);
        side.setPreferredSize(new Dimension(218,0));
        side.setBorder(new EmptyBorder(28,16,25,16));
        var list=new JPanel();
        list.setLayout(new BoxLayout(list,BoxLayout.Y_AXIS));list.setOpaque(false);
        var logo=brand();logo.setBorder(new EmptyBorder(0,10,0,0));list.add(logo);
        list.add(Box.createVerticalStrut(44));
        var caption=text("ĐIỀU HƯỚNG",11,new Color(0x94B3BC),true);
        caption.setBorder(new EmptyBorder(0,12,12,0));list.add(caption);
        var buttons=new JButton[tabs.getTabCount()];
        String[] icons={"▦","◎","≡","↩","▥"};
        for(int i=0;i<buttons.length;i++){
            int index=i;
            String label=tabs.getTitleAt(i);
            int icon=label.startsWith("Sản")?0:label.startsWith("Khách")?1:label.startsWith("Đơn")?2:label.startsWith("Hoàn")?3:4;
            var b=new JButton(icons[icon]+"   "+(icon==2?"Đơn hàng":label));
            buttons[i]=b;b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setMaximumSize(new Dimension(186,46));
            b.putClientProperty("FlatLaf.style","borderWidth: 0; focusWidth: 0; hoverBackground: #254b52; pressedBackground: #2b5558");
            b.addActionListener(e->tabs.setSelectedIndex(index));
            list.add(b);list.add(Box.createVerticalStrut(7));
        }
        Runnable refresh=()->{
            int selected=tabs.getSelectedIndex();
            title.setText(tabs.getTitleAt(selected));
            for(int j=0;j<buttons.length;j++){
                buttons[j].setBackground(j==selected?new Color(0x205550):NAVY);
                buttons[j].setForeground(j==selected?MINT:new Color(0xDBE9F0));
            }
        };
        tabs.addChangeListener(e->refresh.run());refresh.run();
        side.add(list,"North");
        var account=new JPanel(new GridLayout(0,1,0,5));account.setOpaque(false);
        account.setBorder(new EmptyBorder(0,12,0,0));
        account.add(text(role,16,Color.WHITE,true));account.add(text(user,12,MINT,false));
        side.add(account,"South");return side;
    }
}
