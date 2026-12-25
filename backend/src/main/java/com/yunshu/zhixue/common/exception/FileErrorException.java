package com.yunshu.zhixue.common.exception;

import com.yunshu.zhixue.common.response.ApiResponse.FileErrorItem;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * 批量导入行级错误（业务码 30005，04 §2.3 fileErrors）。
 *
 * <p>任一行无效即整份拒绝：HTTP 400 + 30005 + 全部行级错误列表，一行不写库。</p>
 */
@Getter
public class FileErrorException extends BizException {

    public static final int CODE_IMPORT_ROW_INVALID = 30005;

    private final List<FileErrorItem> fileErrors;

    public FileErrorException(String message, List<FileErrorItem> fileErrors) {
        super(CODE_IMPORT_ROW_INVALID, HttpStatus.BAD_REQUEST, message);
        this.fileErrors = fileErrors;
    }
}
