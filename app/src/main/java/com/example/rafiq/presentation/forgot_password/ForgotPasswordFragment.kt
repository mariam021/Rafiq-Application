package com.example.rafiq.presentation.forgot_password

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.addCallback
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.rafiq.R
import com.example.rafiq.databinding.FragmentForgotPasswordBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ForgotPasswordFragment : Fragment() {
    private var _binding: FragmentForgotPasswordBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ForgotPasswordVM by viewModels()

    private val phoneNumber: String by lazy {
        arguments?.getString("phone") ?: ""
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentForgotPasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (phoneNumber.isEmpty()) {
            Toast.makeText(requireContext(),
                getString(R.string.error_phone_number_not_provided), Toast.LENGTH_LONG).show()
            findNavController().popBackStack()
            return
        }

        setupListener()
        setupBackPressHandler()
    }

    private fun setupListener() {
        binding.btnConfirmCode.setOnClickListener {
            val newPassword = binding.etNewPassword.text?.toString()?.trim() ?: ""
            val confirmPassword = binding.etConfirmPassword.text?.toString()?.trim() ?: ""

            val hasUpper = newPassword.any { it.isUpperCase() }
            val hasLower = newPassword.any { it.isLowerCase() }
            val hasSpecial = newPassword.any { !it.isLetterOrDigit() }

            val passwordError = when {
                newPassword.isEmpty() -> getString(R.string.required)
                newPassword.length < 8 -> getString(R.string.minimum_8_character_password)
                !hasUpper -> getString(R.string.uppercase_required)
                !hasLower -> getString(R.string.lowercase_required)
                !hasSpecial -> getString(R.string.special_char_required)
                else -> null
            }

            if (passwordError != null) {
                Toast.makeText(requireContext(), passwordError, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (newPassword != confirmPassword) {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.passwords_do_not_match),
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            lifecycleScope.launch {
                val success = viewModel.resetPassword(phoneNumber, newPassword)
                if (success) {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.password_updated),
                        Toast.LENGTH_SHORT
                    ).show()
                    findNavController().navigate(R.id.action_forgotPasswordFragment_to_logInFragment)
                } else {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.failed_to_update_password),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun setupBackPressHandler() {
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            findNavController().navigate(R.id.action_forgotPasswordFragment_to_confirmationCodeFragment)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}