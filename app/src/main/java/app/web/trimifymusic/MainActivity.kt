package app.web.trimifymusic

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.marginEnd
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.findNavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.onNavDestinationSelected
import androidx.navigation.ui.setupWithNavController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: TrimViewModel by viewModels()

    private val navController: NavController
        get() = findNavController(R.id.nav_host_fragment)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        val toolbar = findViewById<Toolbar>(R.id.topAppBar)
        val upgradeButton = findViewById<View>(R.id.purchase_button)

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
            upgradeButton.visibility = if (it) View.GONE else View.VISIBLE
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            if (viewModel.isPremium.value == false) {
                upgradeButton.visibility = if(destination.id == R.id.upgradeFragment) View.GONE else View.VISIBLE
            }
        }

        upgradeButton.setOnClickListener {
            lifecycleScope.launch {
                delay(150) // Let the button animation play
                navController.navigate(R.id.action_global_upgradeFragment)
            }
        }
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