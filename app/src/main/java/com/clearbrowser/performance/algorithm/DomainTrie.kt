package com.clearbrowser.performance.algorithm

/**
 * Domain Trie data structure optimized for domain-based rule matching.
 * 
 * This Trie is specifically designed for domain matching where domains are stored
 * in reverse order (TLD first) to enable efficient subdomain matching.
 * 
 * For example, "ads.example.com" is stored as ["com", "example", "ads"],
 * allowing efficient matching of both "example.com" and "ads.example.com".
 * 
 * Time Complexity:
 * - Insert: O(k) where k is the number of domain parts
 * - Search: O(k)
 * - Match (with subdomain support): O(k)
 * 
 * Space Complexity: O(n * k) where n is number of domains and k is average parts
 * 
 * Example usage:
 * ```kotlin
 * val trie = DomainTrie<Boolean>()
 * trie.insert("example.com", true)
 * trie.insert("ads.example.com", true)
 * trie.insert("google.com", true)
 * 
 * // Match exact domain
 * trie.search("example.com") // Returns: true
 * 
 * // Match with subdomain support
 * trie.matches("ads.example.com") // Returns: true (matches "ads.example.com")
 * trie.matches("sub.example.com") // Returns: true (matches "example.com")
 * trie.matches("other.com") // Returns: null
 * 
 * // Quick check
 * trie.matchesAny("sub.example.com") // Returns: true
 * ```
 * 
 * @param T The type of value associated with each domain
 * @author ClearBrowser Team
 * @since 1.0.0
 */
class DomainTrie<T> {
    
    private val root = TrieNode<T>()
    
    /**
     * Represents a node in the domain trie.
     * 
     * @property children Map of domain part to child nodes
     * @property value The value stored at this node (non-null if this is a complete domain)
     * @property hasChildren Whether this node has any children
     */
    data class TrieNode<T>(
        val children: MutableMap<String, TrieNode<T>> = mutableMapOf(),
        var value: T? = null,
        var hasChildren: Boolean = false
    )
    
    /**
     * Inserts a domain into the trie.
     * 
     * The domain is split into parts and stored in reverse order (TLD first).
     * For example, "ads.example.com" becomes ["com", "example", "ads"].
     * 
     * @param domain The domain to insert (e.g., "example.com")
     * @param value The value to associate with this domain
     */
    fun insert(domain: String, value: T) {
        val parts = domain.lowercase().split(".").reversed()
        var current = root
        
        parts.forEach { part ->
            current = current.children.getOrPut(part) { TrieNode() }
            current.hasChildren = true
        }
        
        current.value = value
    }
    
    /**
     * Searches for an exact domain match.
     * 
     * @param domain The domain to search for
     * @return The associated value if found, null otherwise
     */
    fun search(domain: String): T? {
        val parts = domain.lowercase().split(".").reversed()
        var current: TrieNode<T>? = root
        
        for (part in parts) {
            current = current?.children?.get(part) ?: return null
        }
        
        return current?.value
    }
    
    /**
     * Matches a host against stored domains, supporting subdomain matching.
     * 
     * This method will match both exact domains and parent domains.
     * For example, if "example.com" is stored, both "example.com" and
     * "sub.example.com" will match.
     * 
     * Returns the value of the most specific (longest) matching domain.
     * 
     * @param host The host to match (e.g., "sub.example.com")
     * @return The value of the most specific matching domain, or null if no match
     */
    fun matches(host: String): T? {
        val parts = host.lowercase().split(".").reversed()
        var current: TrieNode<T>? = root
        var lastMatch: T? = null
        
        for (part in parts) {
            val child = current?.children?.get(part)
            if (child == null) {
                break
            }
            current = child
            if (child.value != null) {
                lastMatch = child.value
            }
        }
        
        return lastMatch
    }
    
    /**
     * Checks if a host matches any stored domain (including parent domains).
     * 
     * More efficient than [matches] when you only need to check for existence.
     * 
     * @param host The host to check
     * @return true if any domain matches, false otherwise
     */
    fun matchesAny(host: String): Boolean {
        val parts = host.lowercase().split(".").reversed()
        var current: TrieNode<T>? = root
        
        for (part in parts) {
            val child = current?.children?.get(part) ?: return false
            current = child
            if (child.value != null) {
                return true
            }
        }
        
        return false
    }
    
    /**
     * Checks if the trie contains a domain that starts with the given prefix.
     * 
     * @param domain The domain prefix to check
     * @return true if any stored domain starts with the prefix
     */
    fun startsWith(domain: String): Boolean {
        val parts = domain.lowercase().split(".").reversed()
        var current: TrieNode<T>? = root
        
        for (part in parts) {
            current = current?.children?.get(part) ?: return false
        }
        
        return true
    }
    
    /**
     * Removes a domain from the trie.
     * 
     * Also removes any empty parent nodes that are no longer needed.
     * 
     * @param domain The domain to remove
     * @return true if the domain was found and removed, false otherwise
     */
    fun remove(domain: String): Boolean {
        val parts = domain.lowercase().split(".").reversed()
        val path = mutableListOf<TrieNode<T>>()
        var current = root
        
        for (part in parts) {
            val child = current.children[part] ?: return false
            path.add(current)
            current = child
        }
        
        if (current.value == null) return false
        
        current.value = null
        
        if (!current.hasChildren && path.isNotEmpty()) {
            for (i in parts.indices.reversed()) {
                val parent = path[i]
                val part = parts[i]
                
                val node = parent.children[part]
                if (node != null && node.value == null && !node.hasChildren) {
                    parent.children.remove(part)
                } else if (node != null) {
                    break
                }
            }
        }
        
        return true
    }
    
    /**
     * Clears all domains from the trie.
     */
    fun clear() {
        root.children.clear()
        root.value = null
        root.hasChildren = false
    }
    
    /**
     * Returns the number of domains stored in the trie.
     * 
     * @return The count of stored domains
     */
    fun size(): Int {
        var count = 0
        val queue = ArrayDeque<TrieNode<T>>()
        queue.add(root)
        
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current.value != null) count++
            queue.addAll(current.children.values)
        }
        
        return count
    }
    
    /**
     * Checks if the trie is empty.
     * 
     * @return true if no domains are stored, false otherwise
     */
    fun isEmpty(): Boolean = root.children.isEmpty()
}
