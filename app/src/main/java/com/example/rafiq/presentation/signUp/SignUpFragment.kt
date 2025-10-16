package com.example.rafiq.presentation.signUp

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.addCallback
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.rafiq.R
import com.example.rafiq.databinding.FragmentSignUpBinding
import com.example.rafiq.domain.repo.contact.ContactRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.system.exitProcess

@AndroidEntryPoint
class SignUpFragment : Fragment() {
    private var _binding: FragmentSignUpBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SignUpVM by viewModels()

    @Inject lateinit var contactRepository: ContactRepository

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSignUpBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupFormValidation()
        setupListeners()
        observeAuthState()
    }

    private fun setupFormValidation() {
        binding.etUserNameSignup.doAfterTextChanged { validateName() }
        binding.etPhoneSignup.doAfterTextChanged { validatePhone() }
        binding.etPasswordSignup.doAfterTextChanged { validatePassword() }
    }

    private fun validateName(): Boolean {
        val name = binding.etUserNameSignup.text?.toString()?.trim() ?: ""
        val isValid = name.length >= 3
        binding.containerUserNameSignup.error = if (isValid) null else getString(R.string.name_too_short)
        return isValid
    }

    private fun validatePhone(): Boolean {
        val phone = binding.etPhoneSignup.text?.toString()?.trim() ?: ""
        val isValid = phone.length == 11 && phone.all { it.isDigit() }
        binding.containerPhoneSignup.error = if (isValid) null else getString(R.string.must_be_11_digit)
        return isValid
    }

    private fun validatePassword(): Boolean {
        val password = binding.etPasswordSignup.text?.toString()?.trim() ?: ""
        val hasUpper = password.any { it.isUpperCase() }
        val hasLower = password.any { it.isLowerCase() }
        val hasSpecial = password.any { !it.isLetterOrDigit() }
        val isValid = password.length >= 8 && hasUpper && hasLower && hasSpecial

        binding.containerPasswordSignup.error = when {
            password.isEmpty() -> getString(R.string.required)
            password.length < 8 -> getString(R.string.minimum_8_character_password)
            !hasUpper -> getString(R.string.uppercase_required)
            !hasLower -> getString(R.string.lowercase_required)
            !hasSpecial -> getString(R.string.special_char_required)
            else -> null
        }

        return isValid
    }

    private fun setupListeners() {
        binding.tvLogIn.setOnClickListener {
            navigateToLogin()
        }

        binding.btnSignUp.setOnClickListener {
            submitForm()
        }

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            showExitDialog()
        }
    }

    private fun submitForm() {
        val name = binding.etUserNameSignup.text?.toString()?.trim() ?: ""
        val phone = binding.etPhoneSignup.text?.toString()?.trim() ?: ""
        val password = binding.etPasswordSignup.text?.toString()?.trim() ?: ""

        if (validateName() && validatePhone() && validatePassword()) {
            viewModel.signUp(name, phone, password)
        } else {
            showFormErrors()
        }
    }

    private fun showFormErrors() {
        val errorMessages = listOfNotNull(
            binding.containerUserNameSignup.error,
            binding.containerPhoneSignup.error,
            binding.containerPasswordSignup.error
        ).joinToString("\n")

        showErrorDialog(getString(R.string.form_errors), errorMessages)
    }

    private fun observeAuthState() {
        viewModel.authState.observe(viewLifecycleOwner) { state ->
            when (state) {
                SignUpVM.AuthState.Idle -> resetUiState()
                SignUpVM.AuthState.Loading -> showLoadingState()
                is SignUpVM.AuthState.Success -> handleAuthSuccess(state)
                is SignUpVM.AuthState.Error -> handleAuthError(state)
            }
        }
    }

    private fun resetUiState() {
        binding.btnSignUp.isEnabled = true
        binding.signupProgressBar.isVisible = false
    }

    private fun showLoadingState() {
        binding.btnSignUp.isEnabled = false
        binding.signupProgressBar.isVisible = true
    }

    private fun handleAuthSuccess(state: SignUpVM.AuthState.Success) {
        lifecycleScope.launch {
            try {
                contactRepository.syncAllContactsFromApi(state.userId)
                navigateToMain()
            } catch (e: Exception) {
                Log.e("SignUpFragment", "Error syncing contacts after signup", e)
                Toast.makeText(requireContext(), R.string.sync_error, Toast.LENGTH_SHORT).show()
                navigateToMain() // Proceed to main despite sync error
            }
        }
    }

    private fun handleAuthError(state: SignUpVM.AuthState.Error) {
        binding.btnSignUp.isEnabled = true
        binding.signupProgressBar.isVisible = false

        val errorMessage = when {
            state.isNetworkError -> getString(R.string.network_error_message)
            state.errorMessage == "User already exists" -> getString(R.string.user_already_exists)
            else -> state.errorMessage
        }

        showErrorDialog(getString(R.string.signup_failed), errorMessage)
    }

    private fun navigateToMain() {
        try {
            findNavController().navigate(R.id.action_signUpFragment_to_mainActivity)
        } catch (e: Exception) {
            Toast.makeText(
                requireContext(),
                getString(R.string.navigation_error, e.message),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun navigateToLogin() {
        try {
            findNavController().navigate(R.id.action_signUpFragment_to_logInFragment)
        } catch (e: Exception) {
            Toast.makeText(
                requireContext(),
                getString(R.string.navigation_error, e.message),
                Toast.LENGTH_SHORT
            ).show()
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