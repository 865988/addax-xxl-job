package com.addax.executor.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ColumnMetaDto {
    private String name;
    private String typeName;
    private Integer columnSize;
    private Boolean nullable;
    private Boolean primaryKey;
    private String remarks;
}
