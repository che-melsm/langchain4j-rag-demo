package com.agent.app;

import java.util.*;
import java.util.stream.*;

public final class Session {
    // A discourse marker alone does not make a new topic a follow-up.
    private static final java.util.regex.Pattern FOLLOW_UP=java.util.regex.Pattern.compile(
            "(?:那(?:么)?|它|这个|还有)?(?:能否|可以|能|要|有|是|需要)?(?:坐|借|容纳|提前)?"
            + "(?:多久|多长时间|多少(?:人|天|次|小时|册)?|几(?:人|天|次|小时|册)|如何操作|怎么办|怎么操作|可以吗|能否)"
            + "[呢吗啊]?[？?。！!]*|(?:那|它|这个|还有)[呢吗][？?。！!]*");
    private final KnowledgeBase kb;
    private final Deque<String> recent=new ArrayDeque<>();
    public Session(KnowledgeBase kb) { this.kb=kb; }
    public void clear() { recent.clear(); }
    public int turns() { return recent.size(); }

    public String answer(String text,boolean live) throws Exception {
        String q=text.strip();
        if(q.isEmpty()) return "请输入问题。";
        String query=q;
        if(!recent.isEmpty() && FOLLOW_UP.matcher(q).matches()) {
            query=recent.getLast()+" "+q;
        }
        var hits=kb.search(query);
        if(hits.isEmpty()) {
            // A follow-up must not cite a previous topic after an unanswered question.
            clear();
            return "未找到相关依据，请补充关键词或咨询工作人员。";
        }
        String evidence=hits.stream().map(h->"["+h.source()+"] "+h.text())
                .collect(Collectors.joining("\n\n"));
        String output=live ? DeepSeek.generate(q,query,evidence) : "本地检索摘录\n"+evidence;
        recent.addLast(query.length()>220 ? q : query);
        if(recent.size()>10) recent.removeFirst();
        return output+"\n来源："+hits.stream().map(KnowledgeBase.Hit::source).collect(Collectors.joining("、"));
    }
}
