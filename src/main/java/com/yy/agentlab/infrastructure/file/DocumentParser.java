package com.yy.agentlab.infrastructure.file;

import com.yy.agentlab.domain.document.ParsedDocument;
import com.yy.agentlab.domain.document.StoredFile;

public interface DocumentParser {
    ParsedDocument parse(StoredFile file);
}
