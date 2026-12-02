package com.addax.executor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@TableName("job_user")
public class JobUser {
    @TableId(type = IdType.AUTO)
    private Integer id;

    private String username;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    /**
     * ROLE_ADMIN or ROLE_USER
     */
    private String role;

    /**
     * Comma-separated project/executor permission ids
     */
    private String permission;
}
