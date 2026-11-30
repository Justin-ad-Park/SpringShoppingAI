package com.example.ailearning.l10rag.lesson0301_standardchunking;

import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.core.io.ClassPathResource;

/** 정책 파일을 읽고 파일 경로를 남긴 채 토큰 수를 기준으로 나눈다. */
public class Lesson0301StandardPolicyChunkLoader {

    public List<Document> loadPolicyChunks(String policyPath, int chunkSize) {
        var policyReader = new TextReader(new ClassPathResource(policyPath));
        policyReader.getCustomMetadata().put("sourcePath", policyPath);
        List<Document> policyDocuments = policyReader.get();

        var policySplitter = TokenTextSplitter.builder()
                .withChunkSize(chunkSize)
                .withMinChunkSizeChars(40)
                .build();
        return policySplitter.apply(policyDocuments);
    }
}
