package com.clearbrowser.ui.whitelist

import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.clearbrowser.R
import com.clearbrowser.security.whitelist.SiteWhitelistManager
import kotlinx.coroutines.launch

class WhitelistActivity : AppCompatActivity() {
    
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: WhitelistAdapter
    private lateinit var fab: FloatingActionButton
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_whitelist)
        
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }
        
        recyclerView = findViewById(R.id.recycler_view)
        fab = findViewById(R.id.fab_add)
        
        adapter = WhitelistAdapter { domain ->
            showDeleteDialog(domain)
        }
        
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
        
        fab.setOnClickListener {
            showAddDialog()
        }
        
        loadWhitelist()
    }
    
    private fun loadWhitelist() {
        lifecycleScope.launch {
            SiteWhitelistManager.getWhitelistFlow(this@WhitelistActivity).collect { domains ->
                adapter.submitList(domains.sorted())
            }
        }
    }
    
    private fun showAddDialog() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            hint = getString(R.string.enter_domain_hint)
        }
        
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_to_whitelist)
            .setMessage(R.string.enter_domain)
            .setView(input)
            .setPositiveButton(R.string.add) { _, _ ->
                val domain = input.text.toString().trim().lowercase()
                if (validateDomain(domain)) {
                    addDomain(domain)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
    
    private fun validateDomain(domain: String): Boolean {
        if (domain.isEmpty()) {
            Toast.makeText(this, R.string.error_empty_domain, Toast.LENGTH_SHORT).show()
            return false
        }
        
        val domainPattern = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")
        if (!domainPattern.matches(domain)) {
            Toast.makeText(this, R.string.error_invalid_domain, Toast.LENGTH_SHORT).show()
            return false
        }
        
        return true
    }
    
    private fun addDomain(domain: String) {
        lifecycleScope.launch {
            try {
                SiteWhitelistManager.addToWhitelist(this@WhitelistActivity, domain)
                Toast.makeText(this@WhitelistActivity, R.string.domain_added, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@WhitelistActivity, R.string.error_add_domain, Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun showDeleteDialog(domain: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.remove_from_whitelist)
            .setMessage(getString(R.string.confirm_remove_domain, domain))
            .setPositiveButton(R.string.remove) { _, _ ->
                removeDomain(domain)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
    
    private fun removeDomain(domain: String) {
        lifecycleScope.launch {
            try {
                SiteWhitelistManager.removeFromWhitelist(this@WhitelistActivity, domain)
                Toast.makeText(this@WhitelistActivity, R.string.domain_removed, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@WhitelistActivity, R.string.error_remove_domain, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
