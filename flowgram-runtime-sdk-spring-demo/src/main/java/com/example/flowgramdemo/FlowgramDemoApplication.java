package com.example.flowgramdemo;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import wang.minggen.flowgram.runtime.node.NodeExecutor;
import wang.minggen.flowgram.runtime.node.builtin.ApacheRuntimeHttpClient;
import wang.minggen.flowgram.runtime.node.builtin.HttpClientOptions;
import wang.minggen.flowgram.runtime.node.builtin.HttpNodeExecutor;

@SpringBootApplication
public class FlowgramDemoApplication {

  public static void main(String[] args) {
    SpringApplication.run(FlowgramDemoApplication.class, args);
  }

  @Bean
  public NodeExecutor demoHttpNodeExecutor() {
    return new HttpNodeExecutor(new ApacheRuntimeHttpClient(HttpClientOptions.builder()
        .allowPrivateNetwork(true)
        .build()));
  }

  @Bean
  public ApplicationListener<ApplicationReadyEvent> flowgramEditorUrlLogger(
      ServletWebServerApplicationContext context) {
    return event -> System.out.println(
        "FlowGram editor URL: http://127.0.0.1:" + context.getWebServer().getPort() + "/flow/");
  }
}
