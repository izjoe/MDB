package shop;

import java.util.*;

class Sale {
    static final String[] ROLES={"Bán hàng","Kế toán","Quản lý","Rà soát"};
    final List<String> history=new ArrayList<>();
    final long total;
    long paid, refunded, pending, approved;
    boolean ordered;
    Sale(long total){ this.total=total; }

    boolean allowed(int role,int action){
        return switch(action){
            case 0 -> role==0 && !ordered;
            case 1 -> role==1 && ordered && paid==0;
            case 2 -> role==0 && paid>refunded && pending==0 && approved==0;
            case 3,4 -> role==2 && pending>0;
            case 5 -> role==1 && approved>0;
            default -> false;
        };
    }
    static final String[] ACTIONS={"Tạo đơn","Thu đủ tiền","Yêu cầu hoàn","Duyệt","Từ chối","Chi hoàn"};
    void act(int role,int action,long amount){
        if(!allowed(role,action)) throw new IllegalStateException();
        long value=switch(action){
            case 0 -> {ordered=true; yield total;}
            case 1 -> paid=total;
            case 2 -> {
                if(amount<=0 || amount>paid-refunded-approved)
                    throw new IllegalArgumentException("Số tiền phải lớn hơn 0 và trong hạn mức.");
                yield pending=amount;
            }
            case 3,4 -> {
                long old=pending;
                if(action==3) approved=pending;
                pending=0;
                yield old;
            }
            case 5 -> {long old=approved; refunded+=approved; approved=0; yield old;}
            default -> throw new IllegalStateException();
        };
        history.add(ROLES[role]+"    ·    "+ACTIONS[action]+"    ·    "+money(value));
    }
    static String money(long n){return String.format(Locale.GERMANY,"%,d đ",n);}
}
