package app.web.trimifymusic

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.view.ActionMode
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.findNavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.onNavDestinationSelected
import androidx.navigation.ui.setupWithNavController
import app.web.trimifymusic.billingrepo.BillingManager
import com.android.billingclient.api.BillingClient
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.*
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: TrimViewModel by viewModels()
    @Inject lateinit var billingManager: BillingManager
    private var actionMode: ActionMode? = null

    private val navController: NavController
        get() = findNavController(R.id.nav_host_fragment)

    val actionModeCallback = object : ActionMode.Callback {
        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
            return when (item?.itemId) {
                R.id.delete -> {
                    //viewModel.onTrimListSelectionDeleted()
                    showDeletionConfirmationDialog()
                    true
                }
                else -> false
            }
        }
        override fun onDestroyActionMode(mode: ActionMode?) {
            viewModel.onTrimListSelectionChanged(null)
        }
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            menuInflater.inflate(R.menu.contextual_action_bar, menu)
            return true
        }
        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean { return false }
    }

    private fun showDeletionConfirmationDialog() {
        val numTrims = viewModel.trimListSelection.value?.count()
        val delete = resources.getString(R.string.delete)
        val trims = resources.getString(if (numTrims == 1) R.string.trim else R.string.trims).toLowerCase(Locale.ROOT)
        val message = resources.getString(
                if (numTrims == 1) R.string.trim_selection_delete_confirmation_dialog_message_singular
                else R.string.trim_selection_delete_confirmation_dialog_message_plural
        )
        MaterialAlertDialogBuilder(this)
                .setTitle("$delete $numTrims $trims?")
                .setMessage(message)
                .setNeutralButton(resources.getString(R.string.cancel)) { _, _ -> }
                .setPositiveButton(resources.getString(R.string.accept)) { _, _ ->
                    viewModel.onTrimListSelectionDeleted()
                }
                .show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        val toolbar = findViewById<Toolbar>(R.id.topAppBar)
        val unlockButton = findViewById<View>(R.id.unlock_button)

        val appBarConfiguration = AppBarConfiguration(setOf(navController.graph.startDestination,
                R.id.welcomeFragment,
                R.id.connectionErrorFragment))

        toolbar.setupWithNavController(navController, appBarConfiguration)
        setSupportActionBar(toolbar)

        viewModel.controllerEnabled.observe(this) { enabled ->
            actionOnService(this, if (enabled) Actions.START else Actions.STOP)
        }

        viewModel.getConnectionStatus().observe(this) {
            if (it.error != null) navController.navigate(R.id.action_global_connectionErrorFragment)
        }

        viewModel.isPremium.observe(this) {
            unlockButton.visibility =
                    when {
                        it -> View.GONE
                        navController.currentDestination?.id != R.id.premiumFragment -> View.VISIBLE
                        else -> View.GONE
                    }
        }

        viewModel.trimListSelection.observe(this) {
            if (it != null && !it.isEmpty) {
                if (actionMode == null) actionMode = startSupportActionMode(actionModeCallback)
                actionMode?.title = "${it.count()} selected"
            } else {
                actionMode?.finish()
                actionMode = null
            }
        }

        unlockButton.setOnClickListener {
            lifecycleScope.launch {
                delay(150) // Let the button animation play
                navController.navigate(R.id.action_global_premiumFragment)
            }
        }

        lifecycleScope.launch {
            billingManager.queryPurchases(BillingClient.SkuType.INAPP)
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            billingManager.queryPurchases(BillingClient.SkuType.INAPP)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        billingManager.stop()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.top_app_bar, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> {
                return navController.navigateUp()
            }
        }
        return item.onNavDestinationSelected(navController) || super.onOptionsItemSelected(item)
    }
}