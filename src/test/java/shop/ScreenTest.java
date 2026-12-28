package shop;

import java.awt.*;
import java.sql.SQLException;
import javax.swing.*;
import static shop.FlowTest.*;
import static shop.LoginTest.find;

// Drive the actual Swing buttons with deterministic dialog responses, without a display.
class ScreenTest extends Workspace {
    static final String ref="UI-"+System.currentTimeMillis();
    ScreenTest(Catalog db)throws SQLException{super(db,()->{});}
    @Override void warn(String text){throw new AssertionError(text);}
    @Override boolean confirm(String title,Object content){
        if(title.equals("Tạo đơn nháp")){
            JTable t=find((Container)content,JTable.class);
            for(int i=0;i<t.getRowCount();i++){
                switch(t.getValueAt(i,0).toString()){
                    case "101" -> t.setValueAt("1",i,3);
                    case "102" -> t.setValueAt("2",i,3);
                }
            }
        }
        return true;
    }
    @Override boolean form(String title,Object... fields){
        if(title.startsWith("Thanh toán")) ((JTextField)fields[3]).setText(ref);
        else if(title.startsWith("Hoàn tiền")){
            ((JTextField)fields[3]).setText("300000");
            ((JTextField)fields[5]).setText("Kiểm thử giao diện");
        }else throw new AssertionError(title);
        return true;
    }
    void click(Grid grid,String label){
        tabs.setSelectedIndex(grids.indexOf(grid));
        if(grid.table.getRowCount()>0) grid.table.setRowSelectionInterval(0,0);
        for(Component c:grid.tools.getComponents()){
            if(c instanceof JButton b && b.getText().equals(label)){
                b.doClick();
                return;
            }
        }
        throw new AssertionError(label);
    }
    static void runTest()throws Exception{
        try(Catalog s=open(0);Catalog f=open(1);Catalog m=open(2);Catalog v=open(3)){
            var sales=new ScreenTest(s);
            sales.click(sales.orders,"Tạo đơn");
            String id=sales.orders.rows.get(0)[0];
            sales.click(sales.orders,"Xác nhận");
            var finance=new ScreenTest(f);
            check(finance.orders.rows.get(0)[0].equals(id));
            finance.click(finance.orders,"Thu đủ tiền");
            sales.reload();
            sales.click(sales.orders,"Yêu cầu hoàn");
            var manager=new ScreenTest(m);
            manager.click(manager.refunds,"Phê duyệt");
            finance.reload();
            finance.click(finance.refunds,"Xác nhận chi");
            var review=new ScreenTest(v);
            String[] result=review.orders.rows.get(0);
            check(result[0].equals(id)&&result[7].equals("700000")&&result[9].equals(ref));
            System.out.println("Swing workflow OK: order "+id+", "+ref+", retained "+result[7]);
        }
    }
    public static void main(String[] args)throws Exception{
        Theme.install();
        SwingUtilities.invokeAndWait(()->{
            try{runTest();}catch(Exception ex){throw new RuntimeException(ex);}
        });
    }
}
