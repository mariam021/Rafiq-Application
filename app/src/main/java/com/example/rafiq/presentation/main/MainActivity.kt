package com.example.rafiq.presentation.main

import android.content.Context
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.findNavController
import androidx.navigation.navOptions
import com.bumptech.glide.Glide
import com.example.rafiq.R
import com.example.rafiq.data.auth.PrefsManager
import com.example.rafiq.databinding.ActivityMainBinding
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupWithNavController
import com.example.rafiq.domain.repo.user.UserRepository
import com.example.rafiq.utils.LocaleHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import android.util.Log
import androidx.core.view.WindowCompat
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    lateinit var binding: ActivityMainBinding
    private lateinit var appBarConfiguration: AppBarConfiguration
    private lateinit var navController: NavController

    @Inject lateinit var prefsManager: PrefsManager
    @Inject lateinit var userRepository: UserRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        // Apply saved theme
        val prefs = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val isDarkMode = prefs.getBoolean("dark_mode", false)
        AppCompatDelegate.setDefaultNightMode(
            if (isDarkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )

        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        window.statusBarColor = getResources().getColor(R.color.primary2, theme)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller?.isAppearanceLightStatusBars = !isDarkMode

        navController = findNavController(R.id.nav_host_fragment_content)
        appBarConfiguration = AppBarConfiguration(
            setOf(R.id.nav_contacts, R.id.nav_profile, R.id.nav_setting),
            binding.main
        )

        binding.navDrawer.setupWithNavController(navController)
        initListeners()
        updateNavDrawerHeader()
    }

    private fun initListeners() {
        binding.navDrawer.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_contacts -> {
                    navController.navigateSafe(R.id.nav_contacts)
                    true
                }
                R.id.nav_profile -> {
                    navController.navigateSafe(R.id.nav_profile)
                    true
                }
                R.id.nav_setting -> {
                    navController.navigateSafe(R.id.nav_setting)
                    true
                }
                else -> false
            }.also {
                binding.main.closeDrawers()
            }
        }
    }

    fun updateNavDrawerHeader() {
        val headerView = binding.navDrawer.getHeaderView(0)
        val nameTextView = headerView.findViewById<TextView>(R.id.user_name)
        val profileImageView = headerView.findViewById<ImageView>(R.id.personal_img)

        lifecycleScope.launch {
            try {
                Glide.with(this@MainActivity).clear(profileImageView)

                val user = userRepository.fetchCurrentUser()
                nameTextView.text = user.name

                if (!user.image.isNullOrEmpty() && user.image.startsWith("http")) {
                    try {
                        Glide.with(this@MainActivity)
                            .load(user.image)
                            .skipMemoryCache(true)
                            .circleCrop()
                            .placeholder(R.drawable.person)
                            .error(R.drawable.person)
                            .into(profileImageView)
                    } catch (e: Exception) {
                        Log.e("MainActivity", "Failed to load drawer header image: ${e.message}", e)
                        profileImageView.setImageResource(R.drawable.person)
                    }
                } else {
                    profileImageView.setImageResource(R.drawable.person)
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Error updating nav drawer header: ${e.message}", e)
                nameTextView.text = getString(R.string.user_name)
                Glide.with(this@MainActivity)
                    .load(R.drawable.person)
                    .into(profileImageView)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateNavDrawerHeader()
    }

    override fun attachBaseContext(newBase: Context) {
        val sharedPrefs = newBase.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val language = sharedPrefs.getString("language", "en") ?: "en"
        val locale = Locale(language)
        Locale.setDefault(locale)
        val config = newBase.resources.configuration
        config.setLocale(locale)
        val context = newBase?.let { LocaleHelper.updateLocale(it, language) }
        super.attachBaseContext(context)
    }

    private fun performLogout() {
        prefsManager.clearAuthData()
        navController.navigate(R.id.action_nav_contacts_to_logInFragment, null, navOptions {
            popUpTo(R.id.main_nav_graph) { inclusive = true }
        })
        binding.main.closeDrawers()
    }

    override fun onSupportNavigateUp(): Boolean {
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }

    private fun NavController.navigateSafe(destinationId: Int) {
        if (destinationId in appBarConfiguration.topLevelDestinations) {
            navigate(destinationId, null, navOptions {
                popUpTo(graph.startDestinationId) { inclusive = false }
            })
        } else {
            currentDestination?.getAction(destinationId)?.let { navigate(destinationId) }
        }
    }
}