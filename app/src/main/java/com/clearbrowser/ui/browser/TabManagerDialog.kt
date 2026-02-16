package com.clearbrowser.ui.browser

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.clearbrowser.R
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class TabManagerDialog : BottomSheetDialogFragment() {

    private lateinit var tabManager: TabManager
    private lateinit var adapter: TabAdapter
    private var onTabSelected: ((TabInfo) -> Unit)? = null
    private var onNewTabRequested: (() -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.dialog_tabs, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        tabManager = TabManager.getInstance(requireContext())
        
        setupRecyclerView(view)
        setupButtons(view)
        loadTabs()
    }

    private fun setupRecyclerView(view: View) {
        val recyclerView = view.findViewById<RecyclerView>(R.id.recycler_tabs)
        recyclerView.layoutManager = GridLayoutManager(requireContext(), 2)
        
        adapter = TabAdapter(
            onTabClick = { tab ->
                onTabSelected?.invoke(tab)
                dismiss()
            },
            onTabClose = { tab ->
                tabManager.removeTab(tab.id)
                loadTabs()
                if (tabManager.getTabCount() == 0) {
                    dismiss()
                    onNewTabRequested?.invoke()
                }
            }
        )
        recyclerView.adapter = adapter
    }

    private fun setupButtons(view: View) {
        view.findViewById<View>(R.id.btn_add_tab).setOnClickListener {
            onNewTabRequested?.invoke()
            dismiss()
        }
        
        view.findViewById<View>(R.id.btn_close).setOnClickListener {
            dismiss()
        }
        
        view.findViewById<View>(R.id.btn_close_all).setOnClickListener {
            tabManager.clearAllTabs()
            dismiss()
            onNewTabRequested?.invoke()
        }
    }

    private fun loadTabs() {
        val tabs = tabManager.getAllTabs()
        adapter.submitList(tabs.toList())
    }

    companion object {
        fun newInstance(
            onTabSelected: (TabInfo) -> Unit,
            onNewTabRequested: () -> Unit
        ): TabManagerDialog {
            return TabManagerDialog().apply {
                this.onTabSelected = onTabSelected
                this.onNewTabRequested = onNewTabRequested
            }
        }
    }
}
