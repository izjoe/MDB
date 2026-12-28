package shop;

import static shop.FlowTest.*;
import static shop.Catalog.Action.*;
import java.sql.*;
import java.nio.file.*;
import java.util.*;

public class Acceptance {
    public static void main(String[] args)throws Exception {
        if(!Catalog.URL.contains(":15229/"))throw new IllegalStateException("QA only");
        String lines="[{\"id\":101,\"qty\":1},{\"id\":102,\"qty\":2}]";
        try(Catalog manager=open(2)){check(manager.role.equals("R_SHOP_MANAGER"));}
        try(Catalog s=open(0);Catalog f=open(1);Catalog v=open(3);Catalog m=open(2)){
            long id=s.save(ORDER,null,1,0,lines);
            s.save(CONFIRM,id,1);
            long paid=s.save(ORDER,null,1,0,lines);
            s.save(CONFIRM,paid,1);
            f.save(COLLECT,paid,"ACCEPT-01");
            fails(20007,()->f.save(COLLECT,id,"ACCEPT-01"));
            check(number(v,"select count(*) from shop_owner.order_list where reference_no='ACCEPT-01'")==1);
            System.out.println("T02 PASS duplicate reference on two orders rejected");
            String u="SHOP_REVIEW";
            try(var db=DriverManager.getConnection(Catalog.URL,u,Files.readString(Path.of(".local",u)).trim())){
                db.setAutoCommit(false);
                try(var stmt=db.prepareStatement("update shop_owner.payments set amount=1 where order_id=?")){
                    stmt.setLong(1,paid);
                    AuditTest.denied(()->stmt.executeUpdate());
                }finally{db.rollback();}
            }
            check(number(v,"select received from shop_owner.order_list where order_id=?",paid)==1000000);
            System.out.println("T04 PASS direct UPDATE PAYMENTS denied, unchanged 1000000");
            var people=s.query("select c.customer_id,c.name,count(o.order_id) from shop_owner.customer_list c left join shop_owner.order_list o on o.customer_id=c.customer_id where c.customer_id in (1,2) group by c.customer_id,c.name order by c.customer_id");
            check(people.size()==2&&people.get(0)[1].equals(people.get(1)[1])&&!people.get(0)[2].equals("0")&&people.get(1)[2].equals("0"));
            System.out.println("T07 PASS same name, different customer IDs and zero-order customer");
            long a=request(s,paid,100000);
            fails(6550,()->s.save(DECIDE,a,"APPROVED"));
            check(s.role.equals("R_SHOP_SALES")&&number(v,"select count(*) from shop_owner.refund_list where refund_id=? and state='PENDING'",a)==1);
            System.out.println("T10 PASS manager closed, new sales session cannot approve");
            for(long r:new long[]{a,request(s,paid,200000)}){
                m.save(DECIDE,r,"APPROVED");
                f.save(PAY,r);
            }
            var totals=v.query("select total,received,refunded,retained from shop_owner.order_list where order_id=?",paid).get(0);
            check(Arrays.equals(totals,new String[]{"1000000","1000000","300000","700000"}));
            System.out.println("T01 T08 PASS two lines + two paid refunds "+Arrays.toString(totals));
            long n=number(v,"select count(*) from shop_owner.order_list");
            fails(20005,()->s.save(ORDER,null,2,0,lines.replace("\"qty\":2","\"qty\":0")));
            check(number(v,"select count(*) from shop_owner.order_list")==n);
            System.out.println("T09 invalid second line rejected, no new order in view");
        }
    }
}
