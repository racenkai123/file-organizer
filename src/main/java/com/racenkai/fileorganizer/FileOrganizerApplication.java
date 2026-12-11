package com.racenkai.fileorganizer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

@SpringBootApplication
public class FileOrganizerApplication {

    static final String URL = "http://localhost:8080";

    @Value("${organizer.open-browser:true}")
    private boolean openBrowser;

    public static void main(String[] args) {
        SpringApplication.run(FileOrganizerApplication.class, args);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void openBrowser() {
        System.out.println("File Organizer is running at " + URL);
        if (openBrowser && System.getProperty("os.name", "").toLowerCase().contains("win")) {
            try {
                new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", URL).start();
            } catch (Exception e) {
                System.out.println("Open " + URL + " in your browser.");
            }
        }
    }
}
