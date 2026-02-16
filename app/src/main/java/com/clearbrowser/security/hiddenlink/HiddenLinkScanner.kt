package com.clearbrowser.security.hiddenlink

import android.util.Log

object HiddenLinkScanner {
    
    private const val TAG = "HiddenLinkScanner"
    
    val scannerScript = """
        (function() {
            window.HiddenLinkScanner = {
                scan: function() {
                    const links = document.querySelectorAll('a[href]');
                    let hiddenCount = 0;
                    const hiddenLinks = [];
                    
                    links.forEach(function(link) {
                        const style = window.getComputedStyle(link);
                        const rect = link.getBoundingClientRect();
                        const hiddenMethods = [];
                        
                        if (style.display === 'none') {
                            hiddenMethods.push('display:none');
                        }
                        
                        if (style.visibility === 'hidden') {
                            hiddenMethods.push('visibility:hidden');
                        }
                        
                        const opacity = parseFloat(style.opacity);
                        if (opacity === 0 || opacity < 0.1) {
                            hiddenMethods.push('opacity:' + opacity);
                        }
                        
                        if (rect.width < 5 || rect.height < 5) {
                            hiddenMethods.push('size:' + rect.width + 'x' + rect.height);
                        }
                        
                        if (rect.top < -1000 || rect.left < -1000) {
                            hiddenMethods.push('position:offscreen');
                        }
                        
                        if (rect.top > window.innerHeight + 100 || rect.left > window.innerWidth + 100) {
                            hiddenMethods.push('position:beyond-viewport');
                        }
                        
                        const zIndex = parseInt(style.zIndex);
                        if (zIndex < -1000) {
                            hiddenMethods.push('z-index:' + zIndex);
                        }
                        
                        const fontSize = parseFloat(style.fontSize);
                        if (fontSize < 1) {
                            hiddenMethods.push('font-size:' + fontSize);
                        }
                        
                        const color = style.color;
                        const bgColor = style.backgroundColor;
                        if (isInvisibleColor(color, bgColor)) {
                            hiddenMethods.push('invisible-color');
                        }
                        
                        if (style.overflow === 'hidden' && (rect.width < 2 || rect.height < 2)) {
                            hiddenMethods.push('overflow:hidden');
                        }
                        
                        if (link.hasAttribute('aria-hidden') && link.getAttribute('aria-hidden') === 'true') {
                            hiddenMethods.push('aria-hidden');
                        }
                        
                        if (hiddenMethods.length > 0) {
                            hiddenCount++;
                            hiddenLinks.push({
                                href: link.href,
                                text: link.innerText ? link.innerText.substring(0, 50) : '',
                                hiddenBy: hiddenMethods.join(', '),
                                element: link.outerHTML.substring(0, 200)
                            });
                            
                            link.remove();
                        }
                    });
                    
                    if (hiddenCount > 0 && window.SecureBrowser && window.SecureBrowser.onHiddenLinksFound) {
                        window.SecureBrowser.onHiddenLinksFound(JSON.stringify(hiddenLinks));
                    }
                    
                    return hiddenCount;
                },
                
                isInvisibleColor: function(color, bgColor) {
                    const transparentPatterns = [
                        'rgba(0, 0, 0, 0)',
                        'rgba(0,0,0,0)',
                        'transparent'
                    ];
                    
                    if (transparentPatterns.includes(color)) {
                        return true;
                    }
                    
                    if (color === bgColor && color !== 'rgb(0, 0, 0)') {
                        return true;
                    }
                    
                    return false;
                }
            };
            
            function isInvisibleColor(color, bgColor) {
                const transparentPatterns = [
                    'rgba(0, 0, 0, 0)',
                    'rgba(0,0,0,0)',
                    'transparent'
                ];
                
                if (transparentPatterns.includes(color)) {
                    return true;
                }
                
                if (color === bgColor && color !== 'rgb(0, 0, 0)') {
                    return true;
                }
                
                return false;
            }
            
            return 'HiddenLinkScanner initialized';
        })();
    """.trimIndent()

    val elementSelectorScript = """
        (function() {
            window.ElementSelector = {
                active: false,
                highlightedElement: null,
                overlay: null,
                originalOutline: '',
                
                start: function() {
                    if (this.active) return;
                    
                    this.active = true;
                    this.createOverlay();
                    document.addEventListener('mouseover', this.onMouseOver, true);
                    document.addEventListener('mouseout', this.onMouseOut, true);
                    document.addEventListener('click', this.onElementClick, true);
                    document.addEventListener('touchstart', this.onTouchStart, true);
                    document.addEventListener('touchend', this.onTouchEnd, true);
                    
                    document.body.style.cursor = 'crosshair';
                },
                
                stop: function() {
                    if (!this.active) return;
                    
                    this.active = false;
                    this.removeOverlay();
                    document.removeEventListener('mouseover', this.onMouseOver, true);
                    document.removeEventListener('mouseout', this.onMouseOut, true);
                    document.removeEventListener('click', this.onElementClick, true);
                    document.removeEventListener('touchstart', this.onTouchStart, true);
                    document.removeEventListener('touchend', this.onTouchEnd, true);
                    
                    if (this.highlightedElement) {
                        this.highlightedElement.style.outline = this.originalOutline;
                        this.highlightedElement = null;
                    }
                    
                    document.body.style.cursor = '';
                },
                
                createOverlay: function() {
                    this.overlay = document.createElement('div');
                    this.overlay.id = 'clearbrowser-selector-overlay';
                    this.overlay.style.cssText = 'position: fixed; top: 0; left: 0; right: 0; background: rgba(0,0,0,0.8); color: white; padding: 12px; z-index: 2147483647; font-size: 14px; text-align: center; font-family: sans-serif;';
                    this.overlay.innerHTML = '<span style="margin-right: 20px;">点击要屏蔽的广告元素</span><button id="clearbrowser-cancel-btn" style="background: #fff; border: none; padding: 6px 16px; border-radius: 4px; cursor: pointer;">取消</button>';
                    document.body.appendChild(this.overlay);
                    
                    var cancelBtn = document.getElementById('clearbrowser-cancel-btn');
                    if (cancelBtn) {
                        cancelBtn.addEventListener('click', function(e) {
                            e.preventDefault();
                            e.stopPropagation();
                            ElementSelector.cancel();
                        });
                    }
                },
                
                removeOverlay: function() {
                    if (this.overlay && this.overlay.parentNode) {
                        this.overlay.parentNode.removeChild(this.overlay);
                    }
                    this.overlay = null;
                },
                
                onMouseOver: function(e) {
                    if (!ElementSelector.active) return;
                    if (e.target === ElementSelector.overlay) return;
                    if (e.target.id === 'clearbrowser-cancel-btn') return;
                    
                    if (ElementSelector.highlightedElement) {
                        ElementSelector.highlightedElement.style.outline = ElementSelector.originalOutline;
                    }
                    
                    ElementSelector.highlightedElement = e.target;
                    ElementSelector.originalOutline = e.target.style.outline;
                    e.target.style.outline = '3px solid #FF0000';
                },
                
                onMouseOut: function(e) {
                    if (!ElementSelector.active) return;
                },
                
                onTouchStart: function(e) {
                    if (!ElementSelector.active) return;
                    if (e.target === ElementSelector.overlay) return;
                    if (e.target.id === 'clearbrowser-cancel-btn') return;
                    
                    e.preventDefault();
                    e.stopPropagation();
                },
                
                onTouchEnd: function(e) {
                    if (!ElementSelector.active) return;
                    if (e.target === ElementSelector.overlay) return;
                    if (e.target.id === 'clearbrowser-cancel-btn') return;
                    
                    e.preventDefault();
                    e.stopPropagation();
                    
                    var touch = e.changedTouches[0];
                    var element = document.elementFromPoint(touch.clientX, touch.clientY);
                    
                    if (element && element !== ElementSelector.overlay) {
                        ElementSelector.selectElement(element);
                    }
                },
                
                onElementClick: function(e) {
                    if (!ElementSelector.active) return;
                    if (e.target === ElementSelector.overlay) return;
                    if (e.target.id === 'clearbrowser-cancel-btn') return;
                    
                    e.preventDefault();
                    e.stopPropagation();
                    e.stopImmediatePropagation();
                    
                    ElementSelector.selectElement(e.target);
                    
                    return false;
                },
                
                selectElement: function(element) {
                    if (!this.active) return;
                    
                    var ruleInfo = this.generateRule(element);
                    
                    if (window.SecureBrowser && window.SecureBrowser.onElementSelected) {
                        window.SecureBrowser.onElementSelected(JSON.stringify(ruleInfo));
                    }
                    
                    this.stop();
                },
                
                generateRule: function(element) {
                    var rules = [];
                    var tagName = element.tagName.toLowerCase();
                    
                    if (element.id) {
                        rules.push({
                            type: 'css',
                            rule: '##' + tagName + '#' + element.id,
                            description: '屏蔽ID为 "' + element.id + '" 的元素'
                        });
                    }
                    
                    if (element.className && typeof element.className === 'string' && element.className.trim().length > 0) {
                        var classes = element.className.trim().split(/\s+/).filter(function(c) { return c.length > 0; });
                        if (classes.length > 0) {
                            var selector = tagName + '.' + classes.join('.');
                            rules.push({
                                type: 'css',
                                rule: '##' + selector,
                                description: '屏蔽类名为 "' + classes.join('.') + '" 的元素'
                            });
                            
                            if (classes.length > 1) {
                                rules.push({
                                    type: 'css',
                                    rule: '##' + tagName + '.' + classes[0],
                                    description: '屏蔽包含类名 "' + classes[0] + '" 的元素'
                                });
                            }
                        }
                    }
                    
                    var parent = element.parentElement;
                    var parentSelector = tagName;
                    while (parent && parent.tagName && parent.tagName !== 'BODY' && parent.tagName !== 'HTML') {
                        var parentTag = parent.tagName.toLowerCase();
                        if (parent.id) {
                            parentSelector = parentTag + '#' + parent.id + ' > ' + parentSelector;
                            rules.push({
                                type: 'css',
                                rule: '##' + parentSelector,
                                description: '屏蔽在 #' + parent.id + ' 内的 ' + tagName + ' 元素'
                            });
                            break;
                        } else if (parent.className && typeof parent.className === 'string' && parent.className.trim().length > 0) {
                            var parentClasses = parent.className.trim().split(/\s+/).filter(function(c) { return c.length > 0; });
                            if (parentClasses.length > 0) {
                                parentSelector = parentTag + '.' + parentClasses[0] + ' > ' + parentSelector;
                                rules.push({
                                    type: 'css',
                                    rule: '##' + parentSelector,
                                    description: '屏蔽在 .' + parentClasses[0] + ' 内的 ' + tagName + ' 元素'
                                });
                                break;
                            }
                        }
                        parent = parent.parentElement;
                    }
                    
                    var href = element.getAttribute ? element.getAttribute('href') : null;
                    if (href && href.length > 0 && !href.startsWith('javascript:') && !href.startsWith('#')) {
                        try {
                            var url = new URL(href, window.location.href);
                            rules.push({
                                type: 'url',
                                rule: '||' + url.hostname + '^',
                                description: '屏蔽来自 "' + url.hostname + '" 的链接'
                            });
                        } catch(err) {}
                    }
                    
                    var images = element.querySelectorAll('img[src]');
                    var iframes = element.querySelectorAll('iframe[src]');
                    var links = element.querySelectorAll('a[href]');
                    
                    images.forEach(function(img) {
                        try {
                            var src = img.src;
                            if (src && !src.startsWith('data:')) {
                                var url = new URL(src);
                                rules.push({
                                    type: 'url',
                                    rule: '||' + url.hostname + '^',
                                    description: '屏蔽来自 "' + url.hostname + '" 的图片'
                                });
                            }
                        } catch(err) {}
                    });
                    
                    iframes.forEach(function(iframe) {
                        try {
                            var src = iframe.src;
                            if (src) {
                                var url = new URL(src);
                                rules.push({
                                    type: 'url',
                                    rule: '||' + url.hostname + '^',
                                    description: '屏蔽来自 "' + url.hostname + '" 的iframe'
                                });
                            }
                        } catch(err) {}
                    });
                    
                    if (links.length > 0) {
                        var firstLink = links[0];
                        try {
                            var linkUrl = new URL(firstLink.href);
                            rules.push({
                                type: 'url',
                                rule: '||' + linkUrl.hostname + '^',
                                description: '屏蔽链接到 "' + linkUrl.hostname + '" 的元素'
                            });
                        } catch(err) {}
                    }
                    
                    var rect = element.getBoundingClientRect();
                    
                    return {
                        tagName: tagName,
                        id: element.id || null,
                        className: element.className || null,
                        width: Math.round(rect.width),
                        height: Math.round(rect.height),
                        innerText: element.innerText ? element.innerText.substring(0, 100) : null,
                        suggestedRules: rules,
                        pageUrl: window.location.href,
                        domain: window.location.hostname
                    };
                },
                
                cancel: function() {
                    this.stop();
                    if (window.SecureBrowser && window.SecureBrowser.onSelectionCancelled) {
                        window.SecureBrowser.onSelectionCancelled();
                    }
                }
            };
            
            return 'ElementSelector initialized';
        })();
    """.trimIndent()

    fun getCombinedScript(): String {
        return """
            $scannerScript
            $elementSelectorScript
        """.trimIndent()
    }
}
