package com.clearbrowser.performance.algorithm

/**
 * Aho-Corasick string matching algorithm implementation.
 * 
 * Aho-Corasick is an efficient multi-pattern string matching algorithm that can
 * search for multiple patterns simultaneously in O(n + m) time, where n is the
 * length of the text and m is the total number of matches.
 * 
 * This implementation is used for fast keyword detection in URLs and content,
 * such as detecting ad keywords, tracker keywords, and malicious keywords.
 * 
 * Time Complexity:
 * - Building the automaton: O(m * k) where m is total pattern length and k is alphabet size
 * - Searching: O(n + m) where n is text length and m is total matches
 * 
 * Space Complexity: O(m * k) for the trie structure
 * 
 * Example usage:
 * ```kotlin
 * val ac = AhoCorasick<String>()
 * ac.addPattern("ads", "ad_keyword")
 * ac.addPattern("track", "tracker_keyword")
 * ac.build()
 * 
 * val matches = ac.search("https://ads.example.com/track")
 * // Returns: [(9, "ad_keyword"), (21, "tracker_keyword")]
 * 
 * val hasMatch = ac.containsAny("https://ads.example.com")
 * // Returns: true
 * ```
 * 
 * @param T The type of output associated with each pattern
 * @author ClearBrowser Team
 * @since 1.0.0
 * @see <a href="https://en.wikipedia.org/wiki/Aho%E2%80%93Corasick_algorithm">Aho-Corasick Algorithm</a>
 */
class AhoCorasick<T> {
    
    private val root = Node<T>()
    
    /**
     * Represents a node in the Aho-Corasick trie structure.
     * 
     * @property children Map of character to child nodes
     * @property failure Failure link for pattern matching
     * @property outputs List of outputs (matched patterns) at this node
     */
    data class Node<T>(
        val children: MutableMap<Char, Node<T>> = mutableMapOf(),
        var failure: Node<T>? = null,
        val outputs: MutableList<T> = mutableListOf()
    )
    
    /**
     * Adds a pattern to the trie structure.
     * 
     * Must be called before [build]. Patterns can be added incrementally,
     * but the automaton must be rebuilt after adding new patterns.
     * 
     * @param pattern The pattern string to add
     * @param output The output value associated with this pattern
     */
    fun addPattern(pattern: String, output: T) {
        var current = root
        for (char in pattern) {
            current = current.children.getOrPut(char) { Node() }
        }
        current.outputs.add(output)
    }
    
    /**
     * Builds the failure links for the Aho-Corasick automaton.
     * 
     * This method must be called after all patterns have been added
     * and before any search operations. It constructs the failure links
     * that allow efficient pattern matching.
     * 
     * Uses BFS (Breadth-First Search) to build failure links level by level.
     */
    fun build() {
        val queue = ArrayDeque<Node<T>>()
        
        root.children.values.forEach { child ->
            child.failure = root
            queue.add(child)
        }
        
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            
            current.children.forEach { (char, child) ->
                var failure = current.failure
                
                while (failure != null && char !in failure.children) {
                    failure = failure.failure
                }
                
                child.failure = failure?.children?.get(char) ?: root
                child.outputs.addAll(child.failure?.outputs ?: emptyList())
                
                queue.add(child)
            }
        }
    }
    
    /**
     * Searches for all pattern matches in the given text.
     * 
     * @param text The text to search in
     * @return List of (endIndex, output) pairs for each match
     */
    fun search(text: String): List<Pair<Int, T>> {
        val results = mutableListOf<Pair<Int, T>>()
        var current = root
        
        for ((index, char) in text.withIndex()) {
            while (current != root && char !in current.children) {
                current = current.failure ?: root
            }
            
            current = current.children[char] ?: root
            
            current.outputs.forEach { output ->
                results.add(index to output)
            }
        }
        
        return results
    }
    
    /**
     * Searches for the first pattern match in the given text.
     * 
     * More efficient than [search] when you only need to know if any pattern matches.
     * 
     * @param text The text to search in
     * @return The output of the first matched pattern, or null if no match
     */
    fun searchFirst(text: String): T? {
        var current = root
        
        for (char in text) {
            while (current != root && char !in current.children) {
                current = current.failure ?: root
            }
            
            current = current.children[char] ?: root
            
            if (current.outputs.isNotEmpty()) {
                return current.outputs.first()
            }
        }
        
        return null
    }
    
    /**
     * Checks if any pattern matches in the given text.
     * 
     * Most efficient method when you only need to check for existence of a match.
     * 
     * @param text The text to search in
     * @return true if any pattern matches, false otherwise
     */
    fun containsAny(text: String): Boolean {
        var current = root
        
        for (char in text) {
            while (current != root && char !in current.children) {
                current = current.failure ?: root
            }
            
            current = current.children[char] ?: root
            
            if (current.outputs.isNotEmpty()) {
                return true
            }
        }
        
        return false
    }
    
    /**
     * Clears all patterns from the automaton.
     */
    fun clear() {
        root.children.clear()
        root.failure = null
        root.outputs.clear()
    }
    
    /**
     * Returns the total number of patterns in the automaton.
     * 
     * @return The count of patterns
     */
    fun size(): Int {
        var count = 0
        val queue = ArrayDeque<Node<T>>()
        queue.add(root)
        
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            count += current.outputs.size
            queue.addAll(current.children.values)
        }
        
        return count
    }
}
