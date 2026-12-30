package com.agent.app;

public class Checks {
    static int count;
    static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
        count++;
        System.out.println("PASS "+label);
    }
    public static void main(String[] args) throws Exception {
        var kb=new KnowledgeBase(null);
        String[][] cases={{"借期有多久","borrow"},{"座位预约","seats"},{"研讨室人数","rooms"},
            {"周末开放时间","hours"},{"取消预约","cancel"},{"签到与迟到","checkin"}};
        for(var pair:cases) check(kb.search(pair[0]).get(0).source().equals(pair[1]+".md#1"),pair[1]);
        check(kb.search("研讨室 座位 开放时间 签到 取消 借阅").size()==3,"top three");
        check(kb.search("苹果园施肥").isEmpty(),"no evidence");
        var one=new Session(kb);
        var two=new Session(kb);
        check(one.answer("图书借阅",false).contains("borrow.md#1"),"citation");
        check(one.answer("那能多久",false).contains("borrow.md#1"),"follow-up");
        check(two.turns()==0,"isolation");
        String changed=one.answer("那研讨室能坐几人？",false);
        check(changed.contains("rooms.md#1") && !changed.contains("borrow.md#1"),
                "new topic after discourse marker excludes old sources");
        String next=one.answer("那能坐几人？",false);
        check(next.contains("rooms.md#1") && !next.contains("borrow.md#1"),"short follow-up uses only the new topic");
        check(one.answer("那苹果园施肥呢？",false).contains("未找到相关依据"),"unrelated question with discourse marker");
        check(one.answer("苹果园施肥",false).contains("未找到相关依据"),"unrelated topic");
        check(one.answer("那能多久",false).contains("未找到相关依据"),"no stale citation after miss");
        check(one.answer("座位预约",false).contains("seats.md#1")
                && one.answer("那能多久",false).contains("seats.md#1"),"follow-up resumes on new evidence");
        for(int i=0;i<12;i++) one.answer("签到",false);
        check(one.turns()==10,"bounded session");
        check(kb.search("   ").isEmpty(),"empty input");
        one.clear();
        check(one.turns()==0,"reset");
        System.out.println(count+" checks passed");
    }
}
