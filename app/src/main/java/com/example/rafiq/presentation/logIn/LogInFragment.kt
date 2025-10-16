package com.example.rafiq.presentation.logIn

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.addCallback
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.rafiq.R
import com.example.rafiq.databinding.FragmentLogInBinding
import com.example.rafiq.domain.repo.contact.ContactRepository
import com.example.rafiq.presentation.main.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.system.exitProcess

@AndroidEntryPoint
class LogInFragment : Fragment() {
    private var _binding: FragmentLogInBinding? = null
    private val binding get() = _binding!!
    private val viewModel: LogInVM by viewModels()

    @Inject lateinit var contactRepository: ContactRepository

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLogInBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (viewModel.checkAuthStatus()) {
            lifecycleScope.launch {
                try {
                    contactRepository.syncAllContactsFromApi(viewModel.repository.getCurrentUser())
                    navigateToMain()
                } catch (e: Exception) {
                    Log.e("LogInFragment", "Error syncing contacts on auth check", e)
                    Toast.makeText(requireContext(), R.string.sync_error, Toast.LENGTH_SHORT).show()
                    navigateToMain()
                }
            }
            return
        }

        setupPhoneNumberFormatting()
        setupListeners()
        observeAuthState()
        setupBackPressHandler()
    }

    private fun setupPhoneNumberFormatting() {
        binding.etPhoneLogin.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                binding.containerPhoneLogin.error = null
            }
        })

        binding.etPasswordLogin.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                binding.containerPasswordLogin.error = null
            }
        })
    }

    private fun setupListeners() {
        binding.btnLogIn.setOnClickListener {
            val phone = binding.etPhoneLogin.text.toString().trim()
            val password = binding.etPasswordLogin.text.toString().trim()

            if (validateInput(phone, password)) {
                viewModel.login(phone, password)
            }
        }

        binding.tvSignUp.setOnClickListener {
            navigateToSignUp()
        }

        binding.tvForgotPassword.setOnClickListener {
            findNavController().navigate(R.id.conformationPhoneFragment)
        }
    }

    private fun validateInput(phone: String, password: String): Boolean {
        var isValid = true

        when {
            phone.isEmpty() -> {
                binding.containerPhoneLogin.error = getString(R.string.phone_required)
                isValid = false
            }
            phone.length != 11 -> {
                binding.containerPhoneLogin.error = getString(R.string.invalid_phone_format)
                isValid = false
            }
            else -> binding.containerPhoneLogin.error = null
        }

        when {
            password.isEmpty() -> {
                binding.containerPasswordLogin.error = getString(R.string.password_required)
                isValid = false
            }
            password.length < 8 -> {
                binding.containerPasswordLogin.error = getString(R.string.password_too_short)
                isValid = false
            }
            else -> binding.containerPasswordLogin.error = null
        }

        return isValid
    }

    private fun observeAuthState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.authState.observe(viewLifecycleOwner) { state ->
                    Log.d("LogInFragment", "Auth state changed: $state")
                    when (state) {
                        LogInVM.AuthState.Idle -> resetUiState()
                        LogInVM.AuthState.Loading -> showLoadingState()
                        is LogInVM.AuthState.Success -> handleAuthSuccess(state)
                        is LogInVM.AuthState.Error -> handleAuthError(state)
                    }
                }
            }
        }
    }

    private fun resetUiState() {
        Log.d("LogInFragment", "Resetting UI state")
        binding.btnLogIn.isEnabled = true
        binding.loginProgressBar.isVisible = false
    }

    private fun showLoadingState() {
        Log.d("LogInFragment", "Showing loading state")
        binding.btnLogIn.isEnabled = false
        binding.loginProgressBar.isVisible = true
    }

    private fun handleAuthSuccess(state: LogInVM.AuthState.Success) {
        Log.d("LogInFragment", "Handling auth success for user ID: ${state.userId}")
        lifecycleScope.launch {
            // Hide ProgressBar immediately
            binding.loginProgressBar.isVisible = false
            binding.btnLogIn.isEnabled = true

            try {
                contactRepository.syncAllContactsFromApi(state.userId)
            } catch (e: Exception) {
                Log.e("LogInFragment", "Error syncing contacts after login", e)
                Toast.makeText(requireContext(), R.string.sync_error, Toast.LENGTH_SHORT).show()
            }

            // Ensure UI is updated before navigating
            view?.post { navigateToMain() }
        }
    }

    private fun handleAuthError(state: LogInVM.AuthState.Error) {
        Log.d("LogInFragment", "Handling auth error: ${state.errorMessage}")
        binding.btnLogIn.isEnabled = true
        binding.loginProgressBar.isVisible = false

        val errorMessage = when {
            state.isNetworkError -> getString(R.string.network_error_message)
            state.errorMessage == "Invalid credentials" -> getString(R.string.invalid_credentials)
            state.errorMessage == "User not found" -> getString(R.string.user_not_found)
            else -> state.errorMessage
        }

        showErrorDialog(
            if (state.errorMessage.contains("reset link", ignoreCase = true))
                getString(R.string.reset_password)
            else
                getString(R.string.login_failed),
            errorMessage
        )
    }

    private fun navigateToMain() {
        Log.d("LogInFragment", "Navigating to MainActivity")
        try {
            findNavController().navigate(R.id.action_logInFragment_to_mainActivity)
        } catch (e: Exception) {
            Log.e("LogInFragment", "Navigation to MainActivity failed", e)
            Toast.makeText(
                requireContext(),
                getString(R.string.navigation_error, e.message),
                Toast.LENGTH_SHORT
            ).show()
            // Fallback: Start MainActivity explicitly
            startActivity(Intent(requireContext(), MainActivity::class.java))
            requireActivity().finish()
        }
    }

    private fun navigateToSignUp() {
        Log.d("LogInFragment", "Navigating to SignUpFragment")
        try {
            findNavController().navigate(R.id.action_logInFragment_to_signUpFragment)
        } catch (e: Exception) {
            Log.e("LogInFragment", "Navigation to SignUpFragment failed", e)
            Toast.makeText(
                requireContext(),
                getString(R.string.navigation_error, e.message),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun setupBackPressHandler() {
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            showExitDialog()
        }
    }

    private fun showExitDialog() {
        AlertDialog.Builder(requireContext()).apply {
            setTitle(getString(R.string.exit_app))
            setMessage(getString(R.string.are_you_sure_you_want_to_exit))
            setPositiveButton(getString(R.string.exit)) { _, _ ->
                requireActivity().finishAffinity()
                exitProcess(0)
            }
            setNegativeButton(getString(R.string.cancel)) { dialog, _ ->
                dialog.dismiss()
            }
            show()
        }
    }

    private fun showErrorDialog(title: String, message: String) {
        AlertDialog.Builder(requireContext()).apply {
            setTitle(title)
            setMessage(message)
            setPositiveButton(getString(R.string.ok)) { dialog, _ ->
                dialog.dismiss()
            }
            show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}