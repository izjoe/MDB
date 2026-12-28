package shop;

import java.awt.*;
import java.math.BigInteger;
import java.sql.SQLException;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;
import javax.swing.border.*;

final class Reports extends JPanel {
    final Catalog db;
    final JTextField from=new JTextField(10),to=new JTextField(10);
    final JLabel[] values=new JLabel[4];
    final JLabel range=new JLabel();
    final JTabbedPane pages=new JTabbedPane();
    final JTable daily=table("Ngày|Đơn đã thu|Thu|Chi hoàn|Thu ròng",2,3,4);
    final JTable monthly=table("Tháng|Đơn đã thu|Thu|Chi hoàn|Thu ròng|Δ kỳ trước",2,3,4,5);
    final JTable log=table("Sự kiện|Đơn|Mã hoàn|Số tiền|Tài khoản|Trước|Sau|Thời gian VN",3);
    final JTable exceptions=table("Mã đơn / hoàn / tài khoản|Quy tắc|Chi tiết");
    final JTable samples=table("Mã mẫu|Quy tắc|Chi tiết");
    final JTable access=table("Tài khoản|Nguồn quyền|Quyền|Đối tượng|Đối chiếu|Kiểm tra lúc");
    final JTextField trace=new JTextField(12);
    LocalDate start,end;
    double paidShare;
    final JPanel mix=new JPanel(){
        public Dimension getPreferredSize(){return new Dimension(200,68);}
        protected void paintComponent(Graphics g){
            super.paintComponent(g);
            Graphics2D a=(Graphics2D)g.create();
            a.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int w=getWidth();
            a.setColor(Color.WHITE);a.fillRoundRect(0,0,w,68,18,18);
            a.setColor(Theme.INK);a.setFont(getFont().deriveFont(Font.BOLD,14f));
            a.drawString("Tỷ lệ chi hoàn trên tổng thu",18,25);
            String label=Double.isNaN(paidShare)?"Không có khoản thu":String.format(java.util.Locale.GERMANY,"%.1f %%",100*paidShare);
            a.drawString(label,w-18-a.getFontMetrics().stringWidth(label),25);
            a.setColor(new Color(0xD8EDE8));a.fillRoundRect(18,39,w-36,10,10,10);
            a.setColor(new Color(0xEF995D));a.fillRoundRect(18,39,(int)((w-36)*Math.min(1,paidShare)),10,10,10);
            a.dispose();
        }
    };
    Reports(Workspace parent){
        super(new BorderLayout(0,12));
        db=parent.db;
        setBorder(new EmptyBorder(10,4,4,4));
        JPanel top=new JPanel(new BorderLayout(0,8));
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));
        JButton apply=new JButton("Áp dụng"),all=new JButton("Toàn kỳ");
        Theme.primary(apply);
        from.putClientProperty("JTextField.placeholderText","YYYY-MM-DD");
        to.putClientProperty("JTextField.placeholderText","YYYY-MM-DD");
        controls.add(new JLabel("Từ")); controls.add(from);
        controls.add(new JLabel("đến")); controls.add(to);
        controls.add(new JLabel("Giờ VN   ")); controls.add(apply);controls.add(all);
        apply.addActionListener(e->parent.perform(()->filter(from.getText(),to.getText())));
        all.addActionListener(e->parent.perform(()->{from.setText("");to.setText("");filter("","");}));
        top.add(controls,"North");
        JPanel cards=new JPanel(new GridLayout(1,4,10,0));
        String[] names={"Đơn đã thu","Tổng thu","Đã chi hoàn","Thu ròng"};
        for(int i=0;i<4;i++){
            JPanel card=Theme.box(Color.WHITE,18);card.setLayout(new GridLayout(2,1,0,6));
            card.setBackground(i==3?new Color(11,102,90):Color.WHITE);
            card.setBorder(new EmptyBorder(16,18,16,12));
            JLabel label=new JLabel(names[i]);
            values[i]=new JLabel();
            values[i].setFont(label.getFont().deriveFont(Font.BOLD,23f));
            label.setForeground(i==3?Color.WHITE:new Color(43,68,91));
            values[i].setForeground(label.getForeground());
            card.add(label);card.add(values[i]);cards.add(card);
        }
        top.add(cards);
        range.setForeground(Theme.MUTED);
        range.setFont(range.getFont().deriveFont(13f));
        JPanel meta=new JPanel(new BorderLayout(0,9));meta.add(mix,"North");meta.add(range);
        top.add(meta,"South");
        add(top,"North");
        pages.addTab("Theo ngày",new JScrollPane(daily));
        pages.addTab("Theo tháng",new JScrollPane(monthly));
        JPanel history=new JPanel(new BorderLayout());
        JPanel search=new JPanel(new FlowLayout(FlowLayout.LEFT));
        search.add(new JLabel("Mã đơn hoặc mã hoàn")); search.add(trace);
        JButton searchBtn=new JButton("Tra cứu");
        searchBtn.addActionListener(e->parent.perform(this::loadLog));
        trace.addActionListener(e->searchBtn.doClick());
        search.add(searchBtn); history.add(search,"North");
        history.add(new JScrollPane(log));
        pages.addTab("Nhật ký",history);
        pages.addTab("Ngoại lệ Oracle",new JScrollPane(exceptions));
        pages.addTab("Quyền truy cập",new JScrollPane(access));
        pages.addTab("Lỗi mô phỏng",new JScrollPane(samples));
        add(pages);
        pages.addChangeListener(e->describe());
    }
    static JTable table(String labels,int... amounts){
        JTable table=new JTable(new DefaultTableModel(labels.split("\\|"),0){
            public boolean isCellEditable(int r,int c){return false;}
        });
        table.setRowHeight(30);
        table.setAutoCreateRowSorter(true);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(209,234,251));
        table.setSelectionForeground(Color.BLACK);
        for(int col:amounts){
            table.getColumnModel().getColumn(col).setCellRenderer(new DefaultTableCellRenderer(){
                public void setValue(Object v){
                    setHorizontalAlignment(RIGHT);
                    setText(v.toString().isEmpty()?"—":money(new BigInteger(v.toString()))+"  ");
                }
            });
            ((TableRowSorter<?>)table.getRowSorter()).setComparator(col,(a,b)->new BigInteger("".equals(a)?"0":a.toString()).compareTo(new BigInteger("".equals(b)?"0":b.toString())));
        }
        Theme.table(table);
        return table;
    }
    static String money(BigInteger n){return String.format(java.util.Locale.GERMANY,"%,d đ",n);}
    static void fill(JTable table,List<String[]> data){
        var model=(DefaultTableModel)table.getModel();
        model.setRowCount(0);
        for(var row:data)model.addRow(row);
    }
    void filter(String a,String b)throws SQLException{
        try{
            LocalDate first=a.isBlank()?null:LocalDate.parse(a.trim());
            LocalDate last=b.isBlank()?null:LocalDate.parse(b.trim());
            if(first!=null&&last!=null&&first.isAfter(last))throw new IllegalArgumentException("Ngày bắt đầu phải trước hoặc bằng ngày cuối.");
            start=first;end=last;
            load();
        }catch(DateTimeParseException ex){throw new IllegalArgumentException("Nhập ngày dạng YYYY-MM-DD.");}
    }
    String first(){return start==null?"0001-01-01":start.toString();}
    String last(){return end==null?"9999-12-31":end.toString();}
    void describe(){
        String period=(start==null?"Đầu kỳ":first())+" → "+(end==null?"hiện tại":last());
        range.setText(switch(pages.getSelectedIndex()){
            case 1 -> period+"    ·    So với tháng có phát sinh liền trước trong khoảng đã lọc.";
            case 2 -> period+"    ·    Thời điểm thay đổi trạng thái hoàn tiền.";
            case 3 -> "Toàn bộ dữ liệu Oracle và ảnh chụp quyền gần nhất    ·    "+exceptions.getRowCount()+" ngoại lệ, không gồm mẫu thử.";
            case 4 -> "Quyền tại lần chụp gần nhất, không phụ thuộc bộ lọc ngày. Chạy ./audit.sh để cập nhật rồi tải lại.";
            case 5 -> "Dữ liệu kiểm thử riêng    ·    "+samples.getRowCount()+" cảnh báo mẫu, không tính vào doanh thu.";
            default -> period+"    ·    Ngày thu và ngày chi tính riêng. Không tính khoản đã duyệt nhưng chưa chi.";
        });
    }
    void loadLog()throws SQLException{
        String key=trace.getText().trim();
        if(!key.matches("[0-9]*"))throw new IllegalArgumentException("Mã tra cứu chỉ gồm chữ số.");
        var rows=db.query("""
            select event_id,order_id,refund_id,amount,actor,old_state,new_state,to_char(changed_local,'YYYY-MM-DD HH24:MI:SS')
            from shop_owner.audit_trail where trunc(changed_local) between to_date(?,'YYYY-MM-DD') and to_date(?,'YYYY-MM-DD')
            and (? is null or to_char(order_id)=? or to_char(refund_id)=?) order by event_id desc
            """,first(),last(),key,key,key);
        for(String[] row:rows){row[5]=Workspace.display(row[5]);row[6]=Workspace.display(row[6]);}
        fill(log,rows);
    }
    void load()throws SQLException{
        var days=db.query("""
            select to_char(business_day,'YYYY-MM-DD'),paid_orders,received,refunded,net from shop_owner.cash_daily
            where business_day between to_date(?,'YYYY-MM-DD') and to_date(?,'YYYY-MM-DD') order by business_day desc
            """,first(),last());
        fill(daily,days);
        for(int i=0;i<4;i++){
            BigInteger total=BigInteger.ZERO;
            for(var day:days)total=total.add(new BigInteger(day[i+1]));
            values[i].setText(i==0?total.toString():money(total));
        }
        double income=0,expense=0;
        for(var d:days){income+=Double.parseDouble(d[2]);expense+=Double.parseDouble(d[3]);}
        paidShare=income==0?Double.NaN:expense/income;
        mix.repaint();
        fill(monthly,db.query("""
            with m as (select trunc(business_day,'MM') period,sum(paid_orders) n,sum(received) income,
            sum(refunded) paid,sum(net) net from shop_owner.cash_daily
            where business_day between to_date(?,'YYYY-MM-DD') and to_date(?,'YYYY-MM-DD')
            group by trunc(business_day,'MM'))
            select to_char(period,'YYYY-MM'),n,income,paid,net,net-lag(net) over(order by period) from m order by period desc
            """,first(),last()));
        loadLog();
        String sql="select id,rule_code,detail from shop_owner.audit_findings where src=? order by rule_code,id";
        fill(exceptions,db.query(sql,"DB"));
        fill(samples,db.query(sql,"LAB"));
        fill(access,db.query("select account_name,via,priv_name,object_name,result,to_char(checked_local,'YYYY-MM-DD HH24:MI') from shop_owner.access_review order by case result when 'OK' then 1 else 0 end,account_name,object_name"));
        describe();
    }
}
