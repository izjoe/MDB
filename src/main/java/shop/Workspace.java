package shop;

import java.awt.*;
import java.sql.SQLException;
import java.util.*;
import java.util.List;
import java.util.regex.Pattern;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.table.*;
import static shop.Catalog.Action.*;
import static shop.Sale.money;

class Workspace extends JPanel {
    final Catalog db;
    final JTabbedPane tabs=new JTabbedPane(){
        public void updateUI(){
            setUI(new javax.swing.plaf.basic.BasicTabbedPaneUI(){
                protected int calculateTabAreaHeight(int placement,int runs,int height){return 0;}
                protected void paintTabArea(Graphics g,int p,int s){}
                protected void paintContentBorder(Graphics g,int p,int s){}
                protected Insets getContentBorderInsets(int p){return new Insets(0,0,0,0);}
            });
        }
    };
    final JLabel status=new JLabel("Chọn một dòng để thao tác  ·  Đơn vị tiền VND");
    final List<Grid> grids=new ArrayList<>();
    final boolean sales,manager,finance;
    Grid orders,refunds;
    Reports reports;
    interface Job {void run() throws SQLException;}

    Workspace(Catalog db,Runnable logout) throws SQLException {
        super(new BorderLayout(12,16));
        this.db=db;
        sales=db.user.equals("SHOP_SALES");
        finance=db.user.equals("SHOP_FINANCE");
        manager=db.user.equals("SHOP_MANAGER");
        String role=Sale.ROLES[Arrays.asList(Catalog.USERS).indexOf(db.user)];
        JPanel content=new JPanel(new BorderLayout(0,15));
        content.setBorder(new javax.swing.border.EmptyBorder(24,14,18,26));
        JPanel head=new JPanel(new BorderLayout());
        JLabel title=Theme.text("",26,Theme.INK,true);
        head.add(title);
        var right=new JPanel(new FlowLayout(FlowLayout.RIGHT,16,0));
        right.add(Theme.text("●  Oracle Free",13,Theme.GREEN,true));
        JButton exit=new JButton("Đăng xuất");
        exit.addActionListener(e->logout.run());
        right.add(exit);head.add(right,"East");
        content.add(head,"North");
        content.add(tabs);
        status.setForeground(Theme.MUTED);
        status.setFont(status.getFont().deriveFont(13f));
        content.add(status,"South");
        add(content);
        products();
        if(sales) customers();
        transactions();
        if(manager || db.user.equals("SHOP_REVIEW")){
            reports=new Reports(this);
            tabs.addTab("Báo cáo & IT Audit",reports);
            if(!manager) tabs.setSelectedComponent(reports);
        }
        add(Theme.navigation(tabs,role,db.user,title),"West");
        reload();
    }

    void reload() throws SQLException {
        for(Grid g:grids) g.load();
        if(reports!=null)reports.load();
    }
    void perform(Job job){
        try { job.run(); }
        catch(SQLException e){
            String message=switch(e.getErrorCode()){
                case 1 -> "Mã đã tồn tại.";
                case 1400,1407 -> "Thiếu dữ liệu bắt buộc.";
                case 12899,1438,6502 -> "Giá trị quá dài hoặc quá lớn.";
                case 2292 -> "Sản phẩm đã có trong đơn. Hãy ngừng bán.";
                case 20001 -> "Giá phải là số nguyên dương.";
                case 20002 -> "Sản phẩm đã xóa hoặc ngừng bán.";
                case 20003 -> "Không tìm thấy khách hàng.";
                case 20004 -> "Đơn đã thay đổi hoặc đã xác nhận. Hãy tải lại.";
                case 20005 -> "Cần ít nhất một sản phẩm với số lượng dương.";
                case 20006 -> "Cần xác nhận đơn trước khi thu tiền.";
                case 20007 -> "Đơn đã thu tiền hoặc mã giao dịch bị trùng.";
                case 20008 -> "Số tiền hoàn phải dương và trong hạn mức.";
                case 20009 -> "Yêu cầu không còn ở trạng thái phù hợp.";
                case 20010 -> "Không được tự duyệt.";
                case 30006,54 -> "Giao dịch đang bận. Hãy tải lại.";
                case 1031,6550,942 -> "Kiểm tra quyền tài khoản.";
                default -> "Lỗi Oracle "+e.getErrorCode()+". Kiểm tra kết nối và tải lại trước khi thử tiếp.";
            };
            warn(message);
        } catch(IllegalArgumentException ex){
            warn(ex instanceof NumberFormatException?"Nhập số nguyên, không có dấu phân cách.":ex.getMessage());
        }
    }
    void warn(String text){JOptionPane.showMessageDialog(this,text,"Kiểm tra",JOptionPane.WARNING_MESSAGE);}
    boolean form(String title,Object... fields){
        JPanel panel=new JPanel(new GridLayout(0,2,10,8));
        for(Object field:fields) panel.add(field instanceof Component c?c:new JLabel(field.toString()));
        return confirm(title,panel);
    }
    boolean confirm(String title,Object content){
        return JOptionPane.showConfirmDialog(this,content,title,JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION;
    }
    void save(Catalog.Action action,Object...args)throws SQLException{
        long id=db.save(action,args);
        String text=id>0?"Đã lưu bản nháp #"+id:"Đã lưu giao dịch";
        status.setText(text);
        try {reload();}
        catch(SQLException e){warn(text+". Chưa tải lại được dữ liệu.");}
    }
    static String display(String value){
        return switch(value){
            case "DRAFT" -> "Nháp";
            case "CONFIRMED" -> "Đã xác nhận";
            case "APPROVED" -> "Chờ chi";
            case "PENDING" -> "Chờ duyệt";
            case "REJECTED" -> "Từ chối";
            case "PAID" -> "Đã chi";
            default -> value;
        };
    }
    class Grid {
        final String sql;
        final JTable table=new JTable();
        final JPanel tools=new JPanel(new FlowLayout(FlowLayout.LEFT,4,0));
        final JTextField filter=new JTextField(12);
        final DefaultTableModel model;
        final TableRowSorter<DefaultTableModel> sorter;
        List<String[]> rows;
        Grid(String title,String sql,String headers,int... currency){
            this.sql=sql;
            model=new DefaultTableModel(headers.split("\\|"),0){
                public boolean isCellEditable(int row,int col){return false;}
            };
            table.setModel(model);
            sorter=new TableRowSorter<>(model);
            table.setRowSorter(sorter);
            table.setRowHeight(32);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.getTableHeader().setReorderingAllowed(false);
            table.setShowVerticalLines(false);
            table.setSelectionBackground(new Color(205,232,255));
            table.setSelectionForeground(Color.BLACK);
            for(int col:currency){
                table.getColumnModel().getColumn(col).setCellRenderer(new DefaultTableCellRenderer(){
                    public void setValue(Object v){
                        setHorizontalAlignment(RIGHT);
                        setText(money(Long.parseLong(v.toString()))+"  ");
                    }
                });
                sorter.setComparator(col,Comparator.comparingLong(v->Long.parseLong(v.toString())));
            }
            Theme.table(table);
            filter.putClientProperty("JTextField.placeholderText","Tìm kiếm…");
            tools.add(filter);
            filter.getDocument().addDocumentListener(new DocumentListener(){
                public void insertUpdate(DocumentEvent e){changedUpdate(e);}
                public void removeUpdate(DocumentEvent e){changedUpdate(e);}
                public void changedUpdate(DocumentEvent e){
                    sorter.setRowFilter(RowFilter.regexFilter("(?iu)"+Pattern.quote(filter.getText().trim())));
                }
            });
            button("Tải lại",()->{reload();status.setText("Đã cập nhật từ Oracle");});
            JPanel page=new JPanel(new BorderLayout(0,12));
            page.setBorder(BorderFactory.createEmptyBorder(12,4,4,4));
            page.add(tools,"North");
            page.add(new JScrollPane(table));
            grids.add(this);
            tabs.addTab(title,page);
        }
        void button(String label,Job job){
            JButton button=new JButton(label);
            if(Set.of("Thêm","Tạo đơn","Phê duyệt","Thu đủ tiền","Xác nhận chi").contains(label)) Theme.primary(button);
            if(label.equals("Xóa")||label.equals("Từ chối"))button.setForeground(new Color(0xB73D3B));
            button.addActionListener(e->perform(job));
            tools.add(button);
        }
        void load()throws SQLException{
            rows=db.query(sql);
            model.setRowCount(0);
            for(String[] row:rows){
                String[] values=Arrays.copyOf(row,model.getColumnCount());
                for(int i=0;i<values.length;i++)
                    if(model.getColumnName(i).startsWith("Trạng thái")) values[i]=display(values[i]);
                model.addRow(values);
            }
        }
        String[] selected(){
            int index=table.getSelectedRow();
            if(index<0) throw new IllegalArgumentException("Chọn một dòng trong bảng.");
            return rows.get(table.convertRowIndexToModel(index));
        }
    }

    void products(){
        var g=new Grid("Sản phẩm",manager?
            "select product_id,name,price,case active when 1 then 'Đang bán' else 'Ngừng bán' end from shop_owner.product_list order by product_id":
            "select product_id,name,price from shop_owner.catalog order by product_id",
            manager?"Mã SP|Sản phẩm|Đơn giá|Kinh doanh":"Mã SP|Sản phẩm|Đơn giá",2);
        if(!manager)return;
        g.button("Thêm",()->product(null));
        g.button("Sửa / ngừng bán",()->product(g.selected()));
        g.button("Xóa",()->{
            String[] r=g.selected();
            if(confirm("Xóa sản phẩm",r[0]+" · "+r[1])) save(REMOVE,r[0]);
        });
    }
    void product(String[] r)throws SQLException{
        var name=new JTextField(r==null?"":r[1],22);
        var price=new JTextField(r==null?"":r[2]);
        var active=new JCheckBox("Đang bán",r==null||r[3].equals("Đang bán"));
        if(form("Sản phẩm","Tên",name,"Giá (VND)",price,"Trạng thái",active))
            save(PRODUCT,r==null?null:r[0],name.getText(),Long.parseLong(price.getText().trim()),active.isSelected()?1:0);
    }
    void customers(){
        var g=new Grid("Khách hàng","select customer_id,name,phone from shop_owner.customer_list order by customer_id desc","Mã KH|Khách hàng|Điện thoại");
        g.button("Thêm",()->customer(null));
        g.button("Cập nhật",()->customer(g.selected()));
    }
    void customer(String[] r)throws SQLException{
        var name=new JTextField(r==null?"":r[1],22);
        var phone=new JTextField(r==null?"":r[2]);
        if(form("Khách hàng","Họ tên",name,"Điện thoại",phone))
            save(CUSTOMER,r==null?null:r[0],name.getText(),phone.getText());
    }
    List<String[]> lines(String id)throws SQLException{
        return db.query("select product_id,name,quantity,price,subtotal from shop_owner.line_list where order_id=? order by product_id",id);
    }
    void draft(String[] row)throws SQLException{
        if(row!=null&&!row[3].equals("DRAFT")) throw new IllegalArgumentException("Chỉ sửa được đơn nháp.");
        var customers=db.query("select customer_id,name from shop_owner.customer_list order by customer_id desc");
        JComboBox<String> client=new JComboBox<>();
        for(String[] c:customers){
            client.addItem(c[0]+" · "+c[1]);
            if(row!=null&&row[1].equals(c[0])) client.setSelectedIndex(client.getItemCount()-1);
        }
        var quantities=new HashMap<String,String>();
        if(row!=null)for(var line:lines(row[0])) quantities.put(line[0],line[2]);
        var model=new DefaultTableModel(new String[]{"Mã SP","Sản phẩm","Giá hiện tại","Số lượng"},0){
            public boolean isCellEditable(int r,int c){return c==3;}
        };
        for(var p:db.items()){
            String id=String.valueOf(p.id());
            model.addRow(new Object[]{id,p.name(),money(p.price()),quantities.getOrDefault(id,"0")});
            quantities.remove(id);
        }
        if(!quantities.isEmpty())throw new IllegalArgumentException("Đơn có sản phẩm ngừng bán. Hãy mở bán lại trước khi sửa.");
        JTable table=new JTable(model);
        table.setRowHeight(30);
        table.setPreferredScrollableViewportSize(new Dimension(600,220));
        JPanel content=new JPanel(new BorderLayout(0,10));
        content.add(client,"North");
        content.add(new JScrollPane(table));
        content.add(new JLabel("Nhập số lượng vào cột cuối. Để 0 để bỏ qua. Lưu nháp sẽ cập nhật giá hiện tại."),"South");
        if(!confirm(row==null?"Tạo đơn nháp":"Sửa đơn #"+row[0],content))return;
        if(table.isEditing())table.getCellEditor().stopCellEditing();
        StringJoiner json=new StringJoiner(",","[","]");
        for(int i=0;i<model.getRowCount();i++){
            int qty=Integer.parseInt(model.getValueAt(i,3).toString().trim());
            if(qty<0)throw new IllegalArgumentException("Số lượng không được âm.");
            if(qty>0)json.add("{\"id\":"+model.getValueAt(i,0)+",\"qty\":"+qty+"}");
        }
        if(client.getSelectedIndex()<0)throw new IllegalArgumentException("Hãy tạo khách hàng trước.");
        save(ORDER,row==null?null:Long.valueOf(row[0]),customers.get(client.getSelectedIndex())[0],
                row==null?0:Integer.parseInt(row[10]),json.toString());
    }
    void transactions(){
        orders=new Grid(finance?"Đơn hàng & thanh toán":"Đơn hàng",
            "select order_id,customer_id,name,state,total,received,refunded,retained,available,reference_no,revision from shop_owner.order_list order by order_id desc",
            "Đơn|Mã KH|Khách hàng|Trạng thái|Tổng đơn|Đã thu|Đã hoàn|Còn giữ|Hạn mức|Mã GD",4,5,6,7,8);
        orders.button("Chi tiết",()->{
            var r=orders.selected();
            var details=new DefaultTableModel(new String[]{"Mã","Sản phẩm","Số lượng","Đơn giá","Thành tiền"},0);
            for(var line:lines(r[0])){
                line[3]=money(Long.parseLong(line[3]));
                line[4]=money(Long.parseLong(line[4]));
                details.addRow(line);
            }
            var t=new JTable(details);
            t.setEnabled(false);t.setRowHeight(30);
            t.setPreferredScrollableViewportSize(new Dimension(640,210));
            JOptionPane.showMessageDialog(this,new JScrollPane(t),"Đơn #"+r[0]+"    ·    "+money(Long.parseLong(r[4]))+"    ·    "+r[9],JOptionPane.PLAIN_MESSAGE);
        });
        if(sales){
            orders.button("Tạo đơn",()->draft(null));
            orders.button("Sửa nháp",()->draft(orders.selected()));
            orders.button("Xác nhận",()->{
                var r=orders.selected();
                if(confirm("Xác nhận đơn #"+r[0],"Chốt đơn "+money(Long.parseLong(r[4]))+" cho "+r[2]+"?"))
                    save(CONFIRM,r[0],r[10]);
            });
            orders.button("Yêu cầu hoàn",()->{
                var r=orders.selected();
                var amount=new JTextField(20);
                var reason=new JTextField();
                if(form("Hoàn tiền đơn #"+r[0],"Hạn mức",money(Long.parseLong(r[8])),"Số tiền",amount,"Lý do",reason)){
                    save(REQUEST,r[0],Long.parseLong(amount.getText().trim()),reason.getText());
                    tabs.setSelectedIndex(grids.indexOf(refunds));
                }
            });
        }
        if(finance) orders.button("Thu đủ tiền",()->{
            var r=orders.selected();
            var ref=new JTextField(24);
            if(form("Thanh toán đơn #"+r[0],"Thu đủ",money(Long.parseLong(r[4])),"Mã giao dịch",ref))
                save(COLLECT,r[0],ref.getText());
        });
        refunds=new Grid("Hoàn tiền","select refund_id,order_id,amount,reason,state,requester,reviewer,cashier from shop_owner.refund_list order by refund_id desc",
                "Mã hoàn|Đơn|Số tiền|Lý do|Trạng thái|Người tạo|Người duyệt|Người chi",2);
        if(manager){
            refunds.button("Phê duyệt",()->decision("APPROVED","Duyệt"));
            refunds.button("Từ chối",()->decision("REJECTED","Từ chối"));
        }
        if(finance) refunds.button("Xác nhận chi",()->decision("PAID","Chi hoàn"));
    }
    void decision(String state,String title)throws SQLException{
        var r=refunds.selected();
        if(!confirm(title+" #"+r[0],"Đơn #"+r[1]+"    ·    "+money(Long.parseLong(r[2]))+"    ·    "+r[3]))return;
        if(state.equals("PAID"))save(PAY,r[0]);
        else save(DECIDE,r[0],state);
    }
}
