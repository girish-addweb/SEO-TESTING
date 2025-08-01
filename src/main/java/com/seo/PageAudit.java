package com.seo;

import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.*;

import java.time.Duration;
import java.util.*;

public class PageAudit {

    private final boolean titleMissing;
    private final boolean titleTooLong;
    private final boolean descriptionMissing;
    private final boolean descriptionTooLong;
    private final boolean h1Missing;
    private final boolean multipleH1;
    private final boolean canonicalMissing;
    private final boolean robotsNoindex;
    private final int imagesWithoutAlt;
    private final boolean viewportMissing;
    private final boolean structuredDataMissing;
    private final long backendMs;
    private final long frontendMs;

    public PageAudit(
            boolean titleMissing,
            boolean titleTooLong,
            boolean descriptionMissing,
            boolean descriptionTooLong,
            boolean h1Missing,
            boolean multipleH1,
            boolean canonicalMissing,
            boolean robotsNoindex,
            int imagesWithoutAlt,
            boolean viewportMissing,
            boolean structuredDataMissing,
            long backendMs,
            long frontendMs) {
        this.titleMissing = titleMissing;
        this.titleTooLong = titleTooLong;
        this.descriptionMissing = descriptionMissing;
        this.descriptionTooLong = descriptionTooLong;
        this.h1Missing = h1Missing;
        this.multipleH1 = multipleH1;
        this.canonicalMissing = canonicalMissing;
        this.robotsNoindex = robotsNoindex;
        this.imagesWithoutAlt = imagesWithoutAlt;
        this.viewportMissing = viewportMissing;
        this.structuredDataMissing = structuredDataMissing;
        this.backendMs = backendMs;
        this.frontendMs = frontendMs;
    }

    /** Runs all SEO checks on the currently loaded page and returns a PageAudit instance. */
    public static PageAudit run(WebDriver driver) {
        // Wait for DOM ready
        new WebDriverWait(driver, Duration.ofSeconds(15))
                .until(d -> "complete".equals(
                        ((JavascriptExecutor) d).executeScript("return document.readyState")));

        JavascriptExecutor js = (JavascriptExecutor) driver;

        String title = driver.getTitle();
        List<WebElement> descMeta = driver.findElements(By.cssSelector("meta[name='description']"));
        List<WebElement> canonTag = driver.findElements(By.cssSelector("link[rel='canonical']"));
        List<WebElement> robotsMeta = driver.findElements(By.cssSelector("meta[name='robots']"));
        List<WebElement> h1s = driver.findElements(By.tagName("h1"));

        boolean viewportMissing = driver.findElements(By.cssSelector("meta[name='viewport']")).isEmpty();
        boolean structuredDataMissing = driver.findElements(By.cssSelector("script[type='application/ld+json']")).isEmpty();

        int imagesWithoutAlt = driver.findElements(By.cssSelector("img:not([alt])")).size();

        Map<String, Number> timing = (Map<String, Number>) js.executeScript("return window.performance.timing");
        long backend = timing.get("responseStart").longValue() - timing.get("navigationStart").longValue();
        long frontend = timing.get("domComplete").longValue() - timing.get("responseStart").longValue();

        return new PageAudit(
                title == null || title.trim().isEmpty(),
                title != null && title.length() > 60,
                descMeta.isEmpty(),
                !descMeta.isEmpty() && descMeta.get(0).getAttribute("content").length() > 165,
                h1s.isEmpty(),
                h1s.size() > 1,
                canonTag.isEmpty(),
                !robotsMeta.isEmpty() && robotsMeta.get(0).getAttribute("content").toLowerCase().contains("noindex"),
                imagesWithoutAlt,
                viewportMissing,
                structuredDataMissing,
                backend,
                frontend
        );
    }

    /** Returns a List of audit results formatted as a CSV row with the provided URL prepended. */
    public List<Object> asRow(String url) {
        return Arrays.asList(
                url,
                titleMissing,
                titleTooLong,
                descriptionMissing,
                descriptionTooLong,
                h1Missing,
                multipleH1,
                canonicalMissing,
                robotsNoindex,
                imagesWithoutAlt,
                viewportMissing,
                structuredDataMissing,
                backendMs,
                frontendMs
        );
    }

    // Public getter methods for ExtentReports (and other consumers)

    public boolean titleMissing() {
        return titleMissing;
    }

    public boolean titleTooLong() {
        return titleTooLong;
    }

    public boolean descriptionMissing() {
        return descriptionMissing;
    }

    public boolean descriptionTooLong() {
        return descriptionTooLong;
    }

    public boolean h1Missing() {
        return h1Missing;
    }

    public boolean multipleH1() {
        return multipleH1;
    }

    public boolean canonicalMissing() {
        return canonicalMissing;
    }

    public boolean robotsNoindex() {
        return robotsNoindex;
    }

    public int imagesWithoutAlt() {
        return imagesWithoutAlt;
    }

    public boolean viewportMissing() {
        return viewportMissing;
    }

    public boolean structuredDataMissing() {
        return structuredDataMissing;
    }

    public long backendMs() {
        return backendMs;
    }

    public long frontendMs() {
        return frontendMs;
    }
}
