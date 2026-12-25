package com.agent.app;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2q.AllMiniLmL6V2QuantizedEmbeddingModel;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.stream.*;

/** Local retrieval with a token-overlap reranker for short Chinese queries. */
public final class KnowledgeBase {
    static final List<String> EXAMPLES=List.of("seats","rooms","checkin","cancel","hours","borrow");
    private final EmbeddingModel encoder=new AllMiniLmL6V2QuantizedEmbeddingModel();
    private final InMemoryEmbeddingStore<TextSegment> vectors=new InMemoryEmbeddingStore<>();
    private final Map<String,String> texts=new LinkedHashMap<>();
    public record Hit(String source, String text, double score) {}

    public KnowledgeBase(Path path) throws IOException {
        if(path==null) {
            for(String name:EXAMPLES) try(var in=KnowledgeBase.class.getResourceAsStream("/documents/"+name+".md")) {
                if(in==null) throw new IOException("Missing example "+name);
                index(name+".md",new String(in.readAllBytes(),StandardCharsets.UTF_8));
            }
        } else {
            try(var files=Files.list(path)) {
                for(var f:files.filter(f -> Files.isRegularFile(f,LinkOption.NOFOLLOW_LINKS))
                        .filter(f -> f.toString().endsWith(".md")).sorted().toList()) {
                    index(f.getFileName().toString(),Files.readString(f));
                }
            }
        }
        if(texts.isEmpty()) throw new IllegalArgumentException("No nonempty Markdown documents");
    }
    private void index(String name,String text) {
        if(text.isBlank()) return;
        int i=0;
        for(var chunk:DocumentSplitters.recursive(300,30).split(Document.from(text))) {
            String id=name+"#"+(++i);
            texts.put(id,chunk.text());
            var segment=TextSegment.from(chunk.text());
            vectors.add(id,encoder.embed(segment).content(),segment);
        }
    }
    private static Set<String> terms(String s) {
        var words=new HashSet<String>();
        var m=java.util.regex.Pattern.compile("[a-z]{3,}|[\\p{IsHan}]+").matcher(s.toLowerCase(Locale.ROOT));
        while(m.find()) {
            var w=m.group();
            if(w.charAt(0)<128) {
                if(!Set.of("can","how","what","the","for","and","when","are","you","from","this").contains(w)) words.add(w);
            } else for(int i=1;i<w.length();i++) words.add(w.substring(i-1,i+1));
        }
        return words;
    }
    public List<Hit> search(String query) {
        var tokens=terms(query);
        if(tokens.isEmpty()) return List.of();
        var v=encoder.embed(query).content();
        var matches=vectors.search(EmbeddingSearchRequest.builder()
                .queryEmbedding(v).maxResults(Math.min(texts.size(),24)).build()).matches();
        List<Hit> out=new ArrayList<>();
        for(var match:matches) {
            String text=texts.get(match.embeddingId());
            Set<String> shared=terms(text);
            shared.retainAll(tokens);
            if(shared.isEmpty()) continue;
            double coverage=(double)shared.size()/tokens.size();
            out.add(new Hit(match.embeddingId(),text,0.55*match.score()+0.45*coverage));
        }
        return out.stream().sorted(Comparator.comparingDouble(Hit::score).reversed()
                .thenComparing(Hit::source)).limit(3).toList();
    }
}
