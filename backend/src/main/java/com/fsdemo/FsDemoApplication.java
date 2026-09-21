package com.fsdemo;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan("com.fsdemo")
@SpringBootApplication
public class FsDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(FsDemoApplication.class, args);
    }
}
