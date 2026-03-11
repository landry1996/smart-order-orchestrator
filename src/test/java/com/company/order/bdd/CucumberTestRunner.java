package com.company.order.bdd;

import org.junit.platform.suite.api.*;

/**
 * Runner Cucumber — Lance tous les scénarios BDD.
 * Configuration :
 *   - features : chemin vers les fichiers .feature
 *   - glue     : package contenant les Step Definitions
 *   - plugin   : rapports de test
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features")
@ConfigurationParameter(key = "cucumber.glue", value = "com.company.order.bdd")
@ConfigurationParameter(key = "cucumber.plugin", value = "pretty, html:target/cucumber-reports/report.html")
@ConfigurationParameter(key = "cucumber.publish.quiet", value = "true")
public class CucumberTestRunner {
}
