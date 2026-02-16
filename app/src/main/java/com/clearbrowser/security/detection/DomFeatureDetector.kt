package com.clearbrowser.security.detection

object DomFeatureDetector {
    
    data class DomAnalysisResult(
        val isClickjacking: Boolean,
        val isHiddenLink: Boolean,
        val riskScore: Int,
        val reasons: List<String>,
        val elementInfo: String
    )
    
    private const val SCRIPT = """
        (function() {
            var config = {
                MIN_OPACITY_THRESHOLD: 0.15,
                MIN_ZINDEX_FOR_OVERLAY: 5,
                MAX_ZINDEX_FOR_LEGITIMATE: 9990,
                MIN_HIDDEN_SIZE: 5,
                MAX_BATCH_COUNT: 15
            };
            
            var result = {
                isClickjacking: false,
                isHiddenLink: false,
                riskScore: 0,
                reasons: [],
                elements: []
            };
            
            function analyzeElement(el) {
                if (!el || !el.tagName) return null;
                if (el.tagName === 'SCRIPT' || el.tagName === 'STYLE' || el.tagName === 'META' || 
                    el.tagName === 'LINK' || el.tagName === 'HEAD' || el.tagName === 'HTML') return null;
                
                try {
                    var style = window.getComputedStyle(el);
                    var analysis = {
                        tag: el.tagName,
                        id: el.id || '',
                        className: (el.className || '').toString().substring(0, 50),
                        position: style.getPropertyValue('position'),
                        display: style.getPropertyValue('display'),
                        visibility: style.getPropertyValue('visibility'),
                        opacity: parseFloat(style.getPropertyValue('opacity')),
                        zIndex: parseInt(style.getPropertyValue('z-index')) || 0,
                        pointerEvents: style.getPropertyValue('pointer-events'),
                        cursor: style.getPropertyValue('cursor'),
                        width: 0,
                        height: 0,
                        top: 0,
                        left: 0,
                        hasHref: !!el.href,
                        hasOnclick: !!el.getAttribute('onclick'),
                        isHidden: false,
                        isClickjacking: false,
                        reasons: []
                    };
                    
                    var rect = el.getBoundingClientRect();
                    analysis.width = rect.width;
                    analysis.height = rect.height;
                    analysis.top = rect.top;
                    analysis.left = rect.left;
                    
                    if (analysis.display === 'none') {
                        analysis.isHidden = true;
                        analysis.reasons.push('display_none');
                    }
                    if (analysis.visibility === 'hidden') {
                        analysis.isHidden = true;
                        analysis.reasons.push('visibility_hidden');
                    }
                    if (analysis.opacity === 0) {
                        analysis.isHidden = true;
                        analysis.reasons.push('opacity_zero');
                    }
                    if (analysis.width <= config.MIN_HIDDEN_SIZE || analysis.height <= config.MIN_HIDDEN_SIZE) {
                        if (analysis.width > 0 && analysis.height > 0) {
                            analysis.isHidden = true;
                            analysis.reasons.push('tiny_size');
                        }
                    }
                    
                    if ((analysis.position === 'fixed' || analysis.position === 'absolute') &&
                        !analysis.isHidden) {
                        
                        if (analysis.opacity > 0 && analysis.opacity < config.MIN_OPACITY_THRESHOLD) {
                            if (analysis.zIndex >= config.MIN_ZINDEX_FOR_OVERLAY && 
                                analysis.zIndex < config.MAX_ZINDEX_FOR_LEGITIMATE) {
                                analysis.isClickjacking = true;
                                analysis.reasons.push('low_opacity_overlay');
                            }
                        }
                        
                        var viewportArea = window.innerWidth * window.innerHeight;
                        var elementArea = analysis.width * analysis.height;
                        if (elementArea > viewportArea * 0.1 && analysis.opacity < 0.2 && analysis.zIndex > 0) {
                            analysis.isClickjacking = true;
                            analysis.reasons.push('large_transparent_overlay');
                        }
                    }
                    
                    return analysis;
                } catch(e) {
                    return null;
                }
            }
            
            function detectBatchPattern() {
                var classCounts = {};
                var allElements = document.querySelectorAll('[class]');
                
                for (var i = 0; i < allElements.length; i++) {
                    var className = allElements[i].className;
                    if (className && typeof className === 'string') {
                        var parts = className.split(/[_\s]/);
                        if (parts.length > 0 && parts[0].length >= 6) {
                            classCounts[parts[0]] = (classCounts[parts[0]] || 0) + 1;
                        }
                    }
                }
                
                var batches = [];
                for (var prefix in classCounts) {
                    if (classCounts[prefix] > config.MAX_BATCH_COUNT) {
                        batches.push({
                            prefix: prefix,
                            count: classCounts[prefix]
                        });
                    }
                }
                
                return batches;
            }
            
            var allElements = document.querySelectorAll('*');
            var clickjackingCount = 0;
            var hiddenLinkCount = 0;
            
            for (var i = 0; i < allElements.length; i++) {
                var analysis = analyzeElement(allElements[i]);
                if (analysis) {
                    if (analysis.isClickjacking) {
                        clickjackingCount++;
                        result.elements.push(analysis);
                        result.reasons.push('clickjacking_' + analysis.tag);
                    }
                    if (analysis.isHidden && (analysis.hasHref || analysis.hasOnclick)) {
                        hiddenLinkCount++;
                        result.reasons.push('hidden_link_' + analysis.tag);
                    }
                }
            }
            
            var batches = detectBatchPattern();
            if (batches.length > 0) {
                result.reasons.push('batch_creation_' + batches[0].count);
                result.riskScore += 30;
            }
            
            result.isClickjacking = clickjackingCount > 0;
            result.isHiddenLink = hiddenLinkCount > 0;
            result.riskScore += clickjackingCount * 15 + hiddenLinkCount * 10;
            result.riskScore = Math.min(result.riskScore, 100);
            
            return JSON.stringify(result);
        })();
    """
    
    fun getDetectionScript(): String = SCRIPT
    
    fun parseResult(jsonResult: String?): DomAnalysisResult {
        if (jsonResult.isNullOrEmpty() || jsonResult == "null") {
            return DomAnalysisResult(
                isClickjacking = false,
                isHiddenLink = false,
                riskScore = 0,
                reasons = emptyList(),
                elementInfo = ""
            )
        }
        
        return try {
            val cleaned = jsonResult
                .replace("^\"".toRegex(), "")
                .replace("\"$".toRegex(), "")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
            
            val isClickjacking = cleaned.contains("\"isClickjacking\":true")
            val isHiddenLink = cleaned.contains("\"isHiddenLink\":true")
            
            val riskMatch = Regex("\"riskScore\":(\\d+)").find(cleaned)
            val riskScore = riskMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
            
            val reasonsMatch = Regex("\"reasons\":\\[([^\\]]*)\\]").find(cleaned)
            val reasons = reasonsMatch?.groupValues?.get(1)
                ?.split(",")
                ?.map { it.replace("\"", "").trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
            
            DomAnalysisResult(
                isClickjacking = isClickjacking,
                isHiddenLink = isHiddenLink,
                riskScore = riskScore,
                reasons = reasons,
                elementInfo = cleaned.take(500)
            )
        } catch (e: Exception) {
            DomAnalysisResult(
                isClickjacking = false,
                isHiddenLink = false,
                riskScore = 0,
                reasons = listOf("parse_error"),
                elementInfo = ""
            )
        }
    }
    
    fun getRemovalScript(): String {
        return """
            (function() {
                var config = {
                    MIN_OPACITY_THRESHOLD: 0.15,
                    MIN_ZINDEX_FOR_OVERLAY: 5,
                    MAX_ZINDEX_FOR_LEGITIMATE: 9990,
                    MAX_BATCH_COUNT: 15
                };
                
                var removed = 0;
                var removedDetails = [];
                
                function isClickjackingElement(el) {
                    if (!el || !el.tagName) return false;
                    if (el.tagName === 'SCRIPT' || el.tagName === 'STYLE' || el.tagName === 'META' || 
                        el.tagName === 'LINK' || el.tagName === 'HEAD' || el.tagName === 'HTML') return false;
                    
                    try {
                        var style = window.getComputedStyle(el);
                        var position = style.getPropertyValue('position');
                        var opacity = parseFloat(style.getPropertyValue('opacity'));
                        var visibility = style.getPropertyValue('visibility');
                        var display = style.getPropertyValue('display');
                        var zIndex = parseInt(style.getPropertyValue('z-index')) || 0;
                        
                        if (display === 'none' || visibility === 'hidden') return false;
                        
                        if (position === 'fixed' || position === 'absolute') {
                            if (opacity > 0 && opacity < config.MIN_OPACITY_THRESHOLD) {
                                if (zIndex >= config.MIN_ZINDEX_FOR_OVERLAY && 
                                    zIndex < config.MAX_ZINDEX_FOR_LEGITIMATE) {
                                    return true;
                                }
                            }
                            
                            var rect = el.getBoundingClientRect();
                            var viewportArea = window.innerWidth * window.innerHeight;
                            var elementArea = rect.width * rect.height;
                            
                            if (elementArea > viewportArea * 0.1 && opacity < 0.2 && zIndex > 0) {
                                return true;
                            }
                        }
                        
                        return false;
                    } catch(e) {
                        return false;
                    }
                }
                
                function removeBatchElements() {
                    var classCounts = {};
                    var allElements = document.querySelectorAll('[class]');
                    
                    for (var i = 0; i < allElements.length; i++) {
                        var className = allElements[i].className;
                        if (className && typeof className === 'string') {
                            var parts = className.split(/[_\s]/);
                            if (parts.length > 0 && parts[0].length >= 6) {
                                classCounts[parts[0]] = (classCounts[parts[0]] || 0) + 1;
                            }
                        }
                    }
                    
                    for (var prefix in classCounts) {
                        if (classCounts[prefix] > config.MAX_BATCH_COUNT) {
                            var elements = document.querySelectorAll('[class^="' + prefix + '"]');
                            for (var i = 0; i < elements.length; i++) {
                                if (isClickjackingElement(elements[i])) {
                                    elements[i].remove();
                                    removed++;
                                }
                            }
                        }
                    }
                }
                
                var allElements = document.querySelectorAll('*');
                for (var i = allElements.length - 1; i >= 0; i--) {
                    if (isClickjackingElement(allElements[i])) {
                        allElements[i].remove();
                        removed++;
                    }
                }
                
                removeBatchElements();
                
                return removed;
            })();
        """
    }
}
