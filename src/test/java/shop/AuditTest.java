package shop;

import static shop.FlowTest.*;
import static shop.Catalog.Action.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import javax.swing.*;

class AuditTest {
    static void denied(Work w)throws Exception{
        try{w.run();throw new AssertionError("Unexpected access");}
        catch(SQLException e){if(!Set.of(942,1031,6550).contains(e.getErrorCode()))throw e;}
    }
    static void screens(Catalog v,Catalog m,Catalog s,Catalog f,long id)throws Exception{
        check(new Workspace(s,()->{}).reports==null && new Workspace(f,()->{}).reports==null);
        check(new Workspace(m,()->{}).reports!=null);
        var report=new Workspace(v,()->{}).reports;
        check(report.samples.getRowCount()==6 && report.exceptions.getRowCount()==0);
        check(report.access.getRowCount()==47);
        check(report.daily.getRowCount()>0);
        String date=(String)report.daily.getValueAt(0,0);
        report.filter(date,date);
        check(report.daily.getRowCount()==1&&report.monthly.getRowCount()==1);
        check(report.daily.getValueAt(0,4).equals(report.monthly.getValueAt(0,4)));
        report.trace.setText(Long.toString(id));
        report.loadLog();
        check(report.log.getRowCount()==5);
        report.filter("2000-01-01","2000-01-02");
        check(report.daily.getRowCount()==0&&report.log.getRowCount()==0&&report.values[0].getText().equals("0"));
        report.filter("","");
        check(report.log.getRowCount()==5);
        System.out.println("Swing PASS: access by role, daily/monthly totals, inclusive and empty dates, trace, reset, 47 grants, 6 LAB, 0 DB");
    }
    public static void main(String[] args)throws Exception{
        Theme.install();
        try(Catalog s=open(0);Catalog f=open(1);Catalog m=open(2);Catalog v=open(3);Catalog second=open(2)){
            denied(()->s.query("select * from shop_owner.audit_trail"));
            denied(()->f.query("select * from shop_owner.access_review"));
            denied(()->m.save(COLLECT,0,"NO"));
            denied(()->v.execute(PAY,0));
            denied(()->v.query("select * from shop_owner.payments"));
            denied(()->s.query("select * from shop_owner.monthly_report"));
            check(v.query("select * from shop_owner.monthly_report").size()==v.query("select * from shop_owner.cash_monthly").size());
            System.out.println("Role restrictions and synonym PASS");
            String lines="[{\"id\":101,\"qty\":1},{\"id\":102,\"qty\":2}]";
            long id=s.save(ORDER,null,1,0,lines);
            s.save(CONFIRM,id,1);
            f.save(COLLECT,id,"AUDIT-"+id);
            long a=request(s,id,700000),b=request(s,id,500000);
            String trail="select old_state,new_state,actor from shop_owner.audit_trail where refund_id=? order by event_id";
            m.execute(DECIDE,a,"APPROVED");
            check(m.query(trail,a).size()==2 && v.query(trail,a).size()==1);
            m.rollback();
            check(m.query(trail,a).size()==1);
            System.out.println("Order #"+id+" rollback PASS: 2 events in session A, 1 visible in review, 1 after rollback");
            m.execute(DECIDE,a,"APPROVED");
            CountDownLatch start=new CountDownLatch(1);
            var competitor=CompletableFuture.runAsync(()->{
                try{start.countDown();fails(20008,()->second.save(DECIDE,b,"APPROVED"));}
                catch(Exception e){throw new CompletionException(e);}
            });
            check(start.await(3,TimeUnit.SECONDS));
            Thread.sleep(500);
            check(!competitor.isDone());
            m.commit();
            competitor.get(8,TimeUnit.SECONDS);
            check(number(v,"select available from shop_owner.order_list where order_id=?",id)==300000);
            check(v.query(trail,b).size()==1);
            System.out.println("T05 PASS: A #"+a+" approved 700000, B #"+b+" blocked pending commit then ORA-20008 for 500000; available 300000");
            second.save(DECIDE,b,"REJECTED");
            f.save(PAY,a);
            fails(20009,()->f.save(PAY,a));
            var history=v.query(trail,a);
            check(history.size()==3);
            check(Arrays.equals(history.get(0),new String[]{"","PENDING","SHOP_SALES"}));
            check(Arrays.equals(history.get(1),new String[]{"PENDING","APPROVED","SHOP_MANAGER"}));
            check(Arrays.equals(history.get(2),new String[]{"APPROVED","PAID","SHOP_FINANCE"}));
            for(var event:history)System.out.println(Arrays.toString(event));
            String[] amounts=v.query("select received,refunded,retained,available from shop_owner.order_list where order_id=?",id).get(0);
            check(Arrays.equals(amounts,new String[]{"1000000","700000","300000","300000"}));
            System.out.println("No double counting or duplicate payout: "+Arrays.toString(amounts));
            SwingUtilities.invokeAndWait(()->{
                try{screens(v,m,s,f,id);}catch(Exception ex){throw new RuntimeException(ex);}
            });
        }
    }
}
