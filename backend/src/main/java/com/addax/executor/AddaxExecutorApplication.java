package com.addax.executor;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.addax.executor.mapper")
@EnableScheduling
public class AddaxExecutorApplication {

    public static void main(String[] args) {
        SpringApplication.run(AddaxExecutorApplication.class, args);
    }
}
