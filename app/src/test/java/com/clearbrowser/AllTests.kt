package com.clearbrowser

import com.clearbrowser.performance.algorithm.AhoCorasickTest
import com.clearbrowser.performance.algorithm.DomainTrieTest
import com.clearbrowser.security.detection.ThreatDetectionEngineTest
import com.clearbrowser.security.detection.UrlFeatureDetectorTest
import com.clearbrowser.data.database.entity.EntitiesTest
import com.clearbrowser.util.UrlUtilsExtendedTest
import org.junit.runner.RunWith
import org.junit.runners.Suite

/**
 * Test suite for all ClearBrowser unit tests.
 * 
 * This suite aggregates all unit tests to enable running them together
 * during the build process.
 * 
 * Usage:
 * ```bash
 * ./gradlew test --tests "com.clearbrowser.AllTests"
 * ```
 */
@RunWith(Suite::class)
@Suite.SuiteClasses(
    // Algorithm tests
    AhoCorasickTest::class,
    DomainTrieTest::class,
    
    // Security detection tests
    ThreatDetectionEngineTest::class,
    UrlFeatureDetectorTest::class,
    
    // Data layer tests
    EntitiesTest::class,
    
    // Utility tests
    UrlUtilsExtendedTest::class,
    
    // Existing tests
    AdBlockerEngineTest::class,
    AdBlockerParameterizedTest::class
)
class AllTests
