package com.clearbrowser.ui.history

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.clearbrowser.R
import com.clearbrowser.databinding.ActivityHistoryBinding
import com.clearbrowser.databinding.DialogClearDataBinding
import com.clearbrowser.ui.browser.BrowserActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@AndroidEntryPoint
class HistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHistoryBinding
    private val viewModel: HistoryViewModel by viewModels()
    private lateinit var adapter: HistoryAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        setupSearch()
        observeData()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(R.string.history_title)
    }

    private fun setupRecyclerView() {
        adapter = HistoryAdapter(
            onItemClick = { historyItem ->
                val intent = Intent(this, BrowserActivity::class.java).apply {
                    putExtra("url", historyItem.url)
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                startActivity(intent)
                finish()
            },
            onItemLongClick = { historyItem ->
                showItemOptionsDialog(historyItem)
                true
            },
            onDeleteClick = { historyItem ->
                viewModel.deleteHistoryItem(historyItem)
            }
        )
        
        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(this@HistoryActivity)
            adapter = this@HistoryActivity.adapter
            setHasFixedSize(true)
        }
    }

    private fun setupSearch() {
        binding.searchInput.addTextChangedListener { text ->
            val query = text?.toString()?.trim() ?: ""
            viewModel.setSearchQuery(query)
        }
        
        binding.searchInput.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus && binding.searchInput.text.isNullOrEmpty()) {
                viewModel.setSearchQuery("")
            }
        }
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.historyItems.collect { items ->
                        adapter.submitList(items)
                        updateEmptyState(items.isEmpty())
                    }
                }
                
                launch {
                    viewModel.isLoading.collect { isLoading ->
                        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
                    }
                }
            }
        }
    }

    private fun updateEmptyState(isEmpty: Boolean) {
        binding.emptyState.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.recyclerView.visibility = if (isEmpty) View.GONE else View.VISIBLE
    }

    private fun showItemOptionsDialog(item: HistoryAdapter.HistoryItem) {
        val options = arrayOf(
            getString(R.string.history_open_in_new_tab),
            getString(R.string.history_copy_url),
            getString(R.string.history_delete)
        )
        
        MaterialAlertDialogBuilder(this)
            .setTitle(item.title ?: item.url)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openInNewTab(item.url)
                    1 -> copyToClipboard(item.url)
                    2 -> viewModel.deleteHistoryItem(item)
                }
            }
            .show()
    }

    private fun openInNewTab(url: String) {
        val intent = Intent(this, BrowserActivity::class.java).apply {
            putExtra("url", url)
            putExtra("new_tab", true)
        }
        startActivity(intent)
    }

    private fun copyToClipboard(url: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val clip = android.content.ClipData.newPlainText("URL", url)
        clipboard.setPrimaryClip(clip)
        android.widget.Toast.makeText(this, R.string.url_copied, android.widget.Toast.LENGTH_SHORT).show()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.history_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            R.id.action_clear_history -> {
                showClearHistoryDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showClearHistoryDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.clear_history_title)
            .setMessage(R.string.clear_history_message)
            .setPositiveButton(R.string.clear) { _, _ ->
                viewModel.clearAllHistory()
                android.widget.Toast.makeText(this, R.string.history_cleared, android.widget.Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    companion object {
        fun newIntent(context: Context): Intent {
            return Intent(context, HistoryActivity::class.java)
        }
    }
}
