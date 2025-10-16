package com.example.rafiq.presentation.splash

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.addCallback
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.rafiq.R
import com.example.rafiq.data.auth.PrefsManager
import com.example.rafiq.databinding.FragmentSplashBinding
import com.example.rafiq.domain.repo.contact.ContactRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SplashFragment : Fragment() {
    private var _binding: FragmentSplashBinding? = null
    private val binding get() = _binding!!

    @Inject lateinit var prefsManager: PrefsManager
    @Inject lateinit var contactRepository: ContactRepository

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSplashBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        checkAuthStateAndNavigate()

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            requireActivity().finish()
        }
    }

    private fun checkAuthStateAndNavigate() {
        val isLoggedIn = prefsManager.authToken != null && prefsManager.userId != -1

        if (isLoggedIn) {
            lifecycleScope.launch {
                contactRepository.syncAllContactsFromApi(prefsManager.userId)
                findNavController().navigate(R.id.action_splashFragment_to_mainActivity)
            }
        } else {
            findNavController().navigate(R.id.action_splashFragment_to_welcomeFragment)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}