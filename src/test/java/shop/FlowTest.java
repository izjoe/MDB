package shop;

import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import static shop.Catalog.Action.*;

public class FlowTest {
    static Catalog open(int i)throws Exception{
        String user=Catalog.USERS[i];
        return Catalog.login(user,Files.readString(Path.of(".local",user)).strip());
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    interface Work {void run()throws Exception;}
    static void fails(int code,Work task)throws Exception{
        try{task.run();throw new AssertionError("Expected "+code);}
        catch(SQLException ex){if(ex.getErrorCode()!=code)throw ex;}
    }
    static long number(Catalog c,String sql,Object...args)throws Exception{
        return Long.parseLong(c.query(sql,args).get(0)[0]);
    }
    static long request(Catalog sales,long id,long amount)throws Exception{
        sales.save(REQUEST,id,amount,"Demo IS210");
        return number(sales,"select max(refund_id) from shop_owner.refund_list where order_id=?",id);
    }
    public static void main(String[] args)throws Exception{
        String key="TEST-"+System.currentTimeMillis();
        try(Catalog sales=open(0);Catalog finance=open(1);Catalog manager=open(2);Catalog review=open(3)){
            manager.save(PRODUCT,null,key,600000,1);
            long product=number(manager,"select product_id from shop_owner.product_list where name=?",key);
            manager.save(REMOVE,product);
            manager.save(PRODUCT,null,key,600000,1);
            long pid=number(manager,"select product_id from shop_owner.product_list where name=?",key);
            sales.save(CUSTOMER,null,key,"0900000000");
            long customer=number(sales,"select customer_id from shop_owner.customer_list where name=?",key);
            sales.save(CUSTOMER,customer,"Khách demo "+customer,"0900000001");
            String lines="[{\"id\":102,\"qty\":2},{\"id\":"+pid+",\"qty\":1}]";
            long id=sales.save(ORDER,null,customer,0,lines);
            String get="select total from shop_owner.order_list where order_id=?";
            sales.save(ORDER,id,customer,1,lines);
            fails(20005,()->sales.save(ORDER,id,customer,2,lines.replace("\"qty\":1","\"qty\":0")));
            check(number(review,get,id)==1000000);
            fails(20006,()->finance.save(COLLECT,id,key));
            sales.save(CONFIRM,id,2);
            fails(20004,()->sales.save(ORDER,id,customer,2,lines));
            manager.save(PRODUCT,pid,"Bàn phím demo "+pid,620000,0);
            fails(2292,()->manager.save(REMOVE,pid));
            check(number(review,get,id)==1000000);
            System.out.println("T11 PASS price history unchanged. Order "+id+" OK: customer, products, draft, rollback, confirm, price history");
            finance.save(COLLECT,id,key);
            fails(20007,()->finance.save(COLLECT,id,key+"X"));
            fails(6550,()->review.save(COLLECT,id,key));
            fails(20008,()->request(sales,id,1000001));
            long a=request(sales,id,300000), b=request(sales,id,800000);
            fails(6550,()->sales.save(DECIDE,a,"APPROVED"));
            manager.execute(DECIDE,a,"APPROVED");
            manager.rollback();
            check(number(review,"select count(*) from shop_owner.event_list where refund_id=?",a)==1);
            try(Catalog other=open(2)){
                manager.execute(DECIDE,a,"APPROVED");
                var blocked=CompletableFuture.runAsync(()->{
                    try {fails(20008,()->other.save(DECIDE,b,"APPROVED"));}
                    catch(Exception e){throw new CompletionException(e);}
                });
                Thread.sleep(350);
                check(!blocked.isDone());
                manager.commit();
                blocked.get(10,TimeUnit.SECONDS);
            }
            manager.save(DECIDE,b,"REJECTED");
            fails(20009,()->finance.save(PAY,b));
            finance.save(PAY,a);
            fails(20009,()->finance.save(PAY,a));
            String[] balance=review.query("select received,refunded,retained,available from shop_owner.order_list where order_id=?",id).get(0);
            check(Arrays.equals(balance,new String[]{"1000000","300000","700000","700000"}));
            System.out.println("T12 PASS repeat payout rejected. Payment "+key+" OK: duplicate, wrong role, rollback, concurrent approvals, rejection, duplicate payout");
            System.out.println("Received / refunded / retained / available "+Arrays.toString(balance));
        }
    }
}
