package com.agent.app;

import java.nio.file.Path;
import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {
        var options=Arrays.asList(args);
        boolean live=options.contains("--live");
        Path folder=options.contains("--docs") ? Path.of(options.get(options.indexOf("--docs")+1)) : null;
        if(live && folder!=null) throw new IllegalArgumentException("自带私有文档仅支持本地检索模式。");
        System.out.println(live?"在线模式：问题与示例资料片段将发送给 DeepSeek。":"本地检索模式，不连接在线大模型。");
        Session session=new Session(new KnowledgeBase(folder));
        System.out.println("示例：研讨室能坐几人？ / 图书借阅 /reset 清除上下文 /exit 退出");
        var input=new Scanner(System.in,java.nio.charset.StandardCharsets.UTF_8);
        while(input.hasNextLine()) {
            var question=input.nextLine().strip();
            if(question.equals("/exit")) break;
            if(question.equals("/reset")) { session.clear(); continue; }
            try { System.out.println(session.answer(question,live)); }
            catch(Exception e) { System.err.println("请求未完成，请检查模型配置或网络。"); }
        }
    }
}
