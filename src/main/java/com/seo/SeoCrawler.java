package com.seo;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import crawlercommons.sitemaps.*;
import org.apache.commons.csv.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.*;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collection;
import java.util.Scanner;
import java.util.stream.Collectors;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;

public class SeoCrawler {

    public static void main(String[] args) throws Exception {

        // Create Scanner to read from console
        Scanner scanner = new Scanner(System.in);

        System.out.print("Enter sitemap URL (e.g., https:example/sitemap.xml): ");
        String sitemapUrl = scanner.nextLine().trim();

        System.out.print("Enter output CSV file path (e.g., C:\\Users\\addweb\\IDEAProjects\\seo-audit\\src\\test\\Seoaudit.csv): ");
        String csvFile = scanner.nextLine().trim();

        // Validate inputs (basic)
        if (sitemapUrl.isEmpty() || csvFile.isEmpty()) {
            System.err.println("Sitemap URL and output CSV path must not be empty.");
            System.exit(1);
        }

        // Initialize ExtentReports

        ExtentSparkReporter sparkReporter = new ExtentSparkReporter("seo-audit-report.html");
        ExtentReports extent = new ExtentReports();
        extent.attachReporter(sparkReporter);


        System.setProperty("Webdriver.chrome.driver", System.getProperty("user.dir") + "/chromedriver");

        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless");            // Headless mode - no browser UI
        options.addArguments("--disable-gpu");         // Disable GPU usage
        options.addArguments("--no-sandbox");          // Required for some environments
        options.addArguments("--window-size=1920,1080");

        System.out.println("Starting sitemap parsing: " + sitemapUrl);

        // --------- 1. Parse the sitemap ----------
        SiteMapParser parser = new SiteMapParser();
        AbstractSiteMap sm;
        try {
            sm = parser.parseSiteMap(new URL(sitemapUrl));
        } catch (Exception e) {
            System.err.println("Failed to parse sitemap: " + e.getMessage());
            e.printStackTrace();
            return;
        }

        if (sm == null) {
            System.err.println("Sitemap parser returned null.");
            return;
        }

        Collection<SiteMapURL> urls;

        if (sm.isIndex()) {
            // Sitemap index: flatten all URLs from all sitemaps inside
            urls = ((SiteMapIndex) sm).getSitemaps().stream()
                    .filter(s -> s instanceof SiteMap)
                    .flatMap(s -> ((SiteMap) s).getSiteMapUrls().stream())
                    .collect(Collectors.toList());  // Java 8 alternative to toList()
        } else if (sm instanceof SiteMap) {
            urls = ((SiteMap) sm).getSiteMapUrls();
        } else {
            System.err.println("Unknown sitemap type.");
            return;
        }

        if (urls.isEmpty()) {
            System.err.println("No URLs found in sitemap.");
            return;
        }

        System.out.println("Total URLs found: " + urls.size());
        System.out.println("Starting SEO audit and writing CSV to: " + csvFile);

        // --------- 2. Initialize CSVPrinter and WebDriver ----------
        try (
                CSVPrinter csv = new CSVPrinter(
                        new OutputStreamWriter(new FileOutputStream(csvFile), StandardCharsets.UTF_8),
                        CSVFormat.DEFAULT.withHeader(
                                "URL", "TitleMissing", "TitleTooLong", "MetaDescMissing", "MetaDescTooLong",
                                "H1Missing", "MultipleH1", "CanonicalMissing", "RobotsNoindex",
                                "ImagesMissingAlt", "ViewportMissing", "StructuredDataMissing",
                                "BackendMS", "FrontendMS"))) {
            WebDriver driver = new ChromeDriver(options);


                driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(30));

            for (SiteMapURL u : urls) {
                String url = u.getUrl().toString();

                // ** Filter out image and asset URLs **
                if (url.matches("(?i).+\\.(jpg|jpeg|png|gif|svg|webp|bmp|tiff|css|js|pdf)$")) {
                    System.out.println("Skipping asset URL: " + url);
                    continue;
                }

                ExtentTest test = extent.createTest("SEO Audit: " + url);
                try {
                    System.out.println("Auditing: " + url);
                    test.info("Navigating to: " + url);
                    driver.navigate().to(url);

                    PageAudit audit = PageAudit.run(driver);

                    if (audit.titleMissing()) test.fail("Title tag is missing");
                    else test.pass("Title tag present");
                    if (audit.titleTooLong()) test.warning("Title tag too long");

                    if (audit.descriptionMissing()) test.fail("Meta description missing");
                    else test.pass("Meta description present");
                    if (audit.descriptionTooLong()) test.warning("Meta description too long");

                    if (audit.h1Missing()) test.fail("H1 tag missing");
                    else test.pass("H1 present");
                    if (audit.multipleH1()) test.warning("Multiple H1 tags found");

                    if (audit.canonicalMissing()) test.fail("Canonical tag missing");
                    else test.pass("Canonical tag present");

                    if (audit.robotsNoindex()) test.fail("Page marked noindex by robots meta tag");

                    if (audit.imagesWithoutAlt() > 0)
                        test.warning(audit.imagesWithoutAlt() + " images missing alt attribute");

                    if (audit.viewportMissing()) test.fail("Viewport meta tag missing");
                    if (audit.structuredDataMissing()) test.warning("Structured data missing");

                    test.info("Backend response time: " + audit.backendMs() + " ms");
                    test.info("Frontend load time: " + audit.frontendMs() + " ms");

                    test.pass("Page SEO audit completed successfully.");

                    csv.printRecord(audit.asRow(url));
                    csv.flush();

                    System.out.println("[OK]  " + url);

                } catch (Exception ex) {
                    test.fail("Exception during audit: " + ex.getMessage());
                    ex.printStackTrace();

                    csv.printRecord(url, "ERROR", ex.getClass().getSimpleName());
                    csv.flush();
                }
            }
        } catch (Exception e) {
            System.err.println("Error during crawling or writing CSV: " + e.getMessage());
            e.printStackTrace();
        } finally {
            extent.flush();
            System.out.println("\nExtent report generated: seo-audit-report.html");
        }

        System.out.println("\nDone! Results written to → " + csvFile);
    }
}