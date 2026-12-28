package shop;

import java.awt.*;
import javax.swing.*;
import java.util.List;
import static shop.Sale.*;

public class App {
    final JPanel panel=new JPanel(new BorderLayout(12,16));
    final JComboBox<String> roles=new JComboBox<>(ROLES);
    final JTextField amount=new JTextField("300000",9);
    final JButton[] buttons=new JButton[6];
    Sale sale;
    boolean demo;
    static final List<Catalog.Item> sample=List.of(new Catalog.Item(101,"Bàn phím",600000),new Catalog.Item(102,"Chuột",200000));
    App(boolean demo){
        this.demo=demo;
        if(demo)panel.setBorder(BorderFactory.createEmptyBorder(24,28,24,28));
        if(demo){
            sale=new Sale(sample.get(0).price()+2*sample.get(1).price());
            roles.addActionListener(e->showCatalog(sample));
            showCatalog(sample);
        }else login();
    }
    Catalog session;
    void logout(){
        if(session!=null){
            try { session.close(); }
            catch(java.sql.SQLException ex){ System.err.println("Lỗi đóng phiên JDBC "+ex.getErrorCode()); }
            session=null;
        }
    }
    static JComponent BoxGap(int n){return (JComponent)Box.createVerticalStrut(n);}
    void login(){
        logout();
        panel.removeAll();
        var user=new JComboBox<>(Catalog.USERS);
        var password=new JPasswordField(22);
        var enter=new JButton("Đăng nhập");
        Theme.primary(enter);
        var status=Theme.text("Oracle Free   ·   FREEPDB1",13,Theme.MUTED,false);
        var title=Theme.text("Đăng nhập",30,Theme.INK,true);
        var form=new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form,BoxLayout.Y_AXIS));
        user.setRenderer(new DefaultListCellRenderer(){
            public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus){
                int at=java.util.Arrays.asList(Catalog.USERS).indexOf(value);
                return super.getListCellRendererComponent(list,at<0?value:ROLES[at]+"   ·   "+value,index,selected,focus);
            }
        });
        password.putClientProperty("JTextField.placeholderText","Nhập mật khẩu Oracle");
        for(JComponent c:new JComponent[]{title,BoxGap(8),Theme.text("Chọn tài khoản để vào cửa hàng.",14,Theme.MUTED,false),
                BoxGap(32),new JLabel("Tài khoản"),BoxGap(8),user,BoxGap(20),new JLabel("Mật khẩu"),BoxGap(8),password,BoxGap(26),enter,BoxGap(18),status}){
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            if(c==user||c==password||c==enter){
                c.setPreferredSize(new Dimension(350,46));
                c.setMaximumSize(new Dimension(350,46));
            }
            form.add(c);
        }
        JPanel wrapper=new JPanel(new GridBagLayout());
        wrapper.setBackground(Color.WHITE);wrapper.add(form);
        var split=new JPanel(new GridLayout(1,2));
        split.add(Theme.cover());split.add(wrapper);panel.add(split);
        password.addActionListener(e->enter.doClick());
        enter.addActionListener(e->{
            int i=user.getSelectedIndex();
            char[] pw=password.getPassword();
            if(pw.length==0){status.setText("Nhập mật khẩu để tiếp tục.");return;}
            enter.setEnabled(false);
            user.setEnabled(false);
            password.setEnabled(false);
            status.setText("Đang kết nối Oracle…");
            password.setText("");
            new SwingWorker<Void,Void>(){
                Catalog opened;
                protected Void doInBackground() throws Exception{
                    try {
                        opened=Catalog.login(Catalog.USERS[i],new String(pw));
                        return null;
                    } catch(Exception ex){
                        if(opened!=null) opened.close();
                        throw ex;
                    } finally {java.util.Arrays.fill(pw,'\0');}
                }
                protected void done(){
                    try{
                        get();
                        var workspace=new Workspace(opened,App.this::login);
                        session=opened;
                        roles.setSelectedIndex(i);
                        panel.removeAll();panel.add(workspace);panel.revalidate();panel.repaint();
                    } catch(Exception ex){
                        if(opened!=null)try{opened.close();}catch(java.sql.SQLException ignored){}
                        enter.setEnabled(true);
                        user.setEnabled(true);
                        password.setEnabled(true);
                        String message="Kiểm tra Oracle tại cổng 15219.";
                        if((ex.getCause()==null?ex:ex.getCause()) instanceof java.sql.SQLException err){
                            if(err.getErrorCode()==1017) message="Sai tài khoản hoặc mật khẩu.";
                            else if(err.getErrorCode()==28000) message="Tài khoản đã bị khóa.";
                            else if("28000".equals(err.getSQLState()) || err.getErrorCode()==942 || err.getErrorCode()==1031)
                                message="Kiểm tra vai trò và quyền đọc danh mục.";
                        }
                        status.setText(message);
                        password.requestFocusInWindow();
                    }
                }
            }.execute();
        });
        panel.revalidate();panel.repaint();
    }
    void showCatalog(List<Catalog.Item> items){
        panel.removeAll();
        JPanel head=new JPanel(new BorderLayout());
        JLabel title=new JLabel(demo?"Đơn hàng  #001   /   Mô phỏng":"Danh mục   /   "+roles.getSelectedItem());
        title.setFont(title.getFont().deriveFont(Font.BOLD,22f));
        head.add(title);
        JPanel controls=new JPanel();
        if(demo)controls.add(roles);
        JButton reset=new JButton(demo?"Làm lại":"Đăng xuất");
        reset.addActionListener(e->{if(demo){sale=new Sale(sale.total);showCatalog(sample);}else login();});
        controls.add(reset);head.add(controls,"East");panel.add(head,"North");
        Object[][] rows=new Object[items.size()][demo?5:3];
        int i=0;
        for(var p:items){
            int q=i+1;
            rows[i++]=demo?new Object[]{p.id(),p.name(),money(p.price()),q,money(q*p.price())}:new Object[]{p.id(),p.name(),money(p.price())};
        }
        JTable table=new JTable(rows,demo?new String[]{"Mã","Sản phẩm","Đơn giá","SL","Thành tiền"}:new String[]{"Mã","Sản phẩm","Đơn giá"});
        table.setDefaultEditor(Object.class,null);table.setRowHeight(32);
        JPanel center=new JPanel(new BorderLayout(8,12));
        center.add(new JScrollPane(table));
        panel.add(center);
        if(!demo) panel.add(new JLabel(session.user+"    ·    "+session.role+"    ·    FREEPDB1    ·    "+items.size()+" sản phẩm"),"South");
        if(demo){
            JPanel bottom=new JPanel(new GridLayout(0,1,0,6));
            JLabel totals=new JLabel("Đã thu   "+money(sale.paid)+"      /      Đã hoàn   "+money(sale.refunded)+"      /      Còn giữ   "+money(sale.paid-sale.refunded));
            totals.setFont(totals.getFont().deriveFont(Font.BOLD,16f));
            totals.setForeground(new Color(0,132,113));bottom.add(totals);
            int next=!sale.ordered?0:sale.paid==0?1:sale.pending>0?3:sale.approved>0?5:2;
            String hint=sale.paid>0&&sale.refunded==sale.paid?"Đã hoàn toàn bộ": "Tiếp theo   ·   "+ROLES[new int[]{0,1,0,2,2,1}[next]]+"   →   "+ACTIONS[next];
            bottom.add(new JLabel(hint+"        |        Hạn mức   "+money(sale.paid-sale.refunded-sale.approved)));
            JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,2,0));
            for(int j=0;j<6;j++){
                int a=j;
                if(a==2)actions.add(amount);
                var b=buttons[a]=new JButton(ACTIONS[a]);
                b.setEnabled(sale.allowed(roles.getSelectedIndex(),a));
                b.addActionListener(e->{
                    try{
                        sale.act(roles.getSelectedIndex(),a,a==2?Long.parseLong(amount.getText().trim()):0);
                        showCatalog(sample);
                    }catch(IllegalArgumentException ex){JOptionPane.showMessageDialog(panel,"Nhập số nguyên dương trong hạn mức, ví dụ 300000.");}
                });
                actions.add(b);
            }
            bottom.add(actions);bottom.add(new JLabel("LỊCH SỬ    /    Dữ liệu mẫu chỉ lưu trong lần chạy này"));
            center.add(bottom,"South");
            JList<String> log=new JList<>(sale.history.toArray(String[]::new));
            log.setFixedCellHeight(24);log.setVisibleRowCount(5);
            panel.add(new JScrollPane(log),"South");
            log.ensureIndexIsVisible(sale.history.size()-1);
        }
        panel.revalidate();panel.repaint();
    }
    public static void main(String[] args)throws Exception{
        String mode=args.length==0?"":args[0];
        if(mode.equals("--check")){Catalog.check();return;}
        Theme.install();
        SwingUtilities.invokeAndWait(()->{
            App app=new App(!mode.isEmpty());
            if(mode.equals("--test")){
                int[] roles={0,1,0,2,1}, actions={0,1,2,3,5};
                for(int i=0;i<5;i++){
                    app.roles.setSelectedIndex(roles[i]);
                    app.buttons[actions[i]].doClick();
                }
                Sale s=app.sale;
                if(s.paid-s.refunded!=700000 || s.history.size()!=5 || s.allowed(1,5) || s.allowed(1,1)) throw new AssertionError();
                app.roles.setSelectedIndex(3);
                for(var b:app.buttons)if(b.isEnabled())throw new AssertionError();
                try{s.act(0,2,700001);throw new AssertionError();}catch(IllegalArgumentException expected){}
                System.out.println(s.history+" OK");
                return;
            }
            JFrame f=new JFrame("IS210   /   Bán hàng và hoàn tiền");
            f.addWindowListener(new java.awt.event.WindowAdapter(){
                public void windowClosing(java.awt.event.WindowEvent e){ app.logout(); }
            });
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);f.setContentPane(app.panel);
            f.setMinimumSize(new Dimension(1090,660));f.setSize(1320,810);f.setLocationRelativeTo(null);f.setVisible(true);
        });
    }
}
