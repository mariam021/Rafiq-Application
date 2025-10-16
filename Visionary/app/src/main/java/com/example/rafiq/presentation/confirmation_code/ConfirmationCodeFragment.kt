package com.example.rafiq.presentation.confirmation_code

import android.os.Bundle
import android.util.Log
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
import com.example.rafiq.databinding.FragmentConfirmationCodeBinding
import com.example.rafiq.presentation.confirmation_phone.ConfirmationPhoneVM
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ConfirmationCodeFragment : Fragment() {
    private var _binding: FragmentConfirmationCodeBinding? = null
    private val binding get() = _binding!!
    private val confirmationCodeVM: ConfirmationCodeVM by viewModels()
    private val confirmationPhoneVM: ConfirmationPhoneVM by viewModels()

    private val phoneNumber: String by lazy {
        arguments?.getString("phone") ?: ""
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentConfirmationCodeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (phoneNumber.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.error_phone_number_not_provided), Toast.LENGTH_LONG).show()
            findNavController().popBackStack()
            return
        }

        setupListener()
        setupBackPressHandler()
    }

    private fun setupListener() {
        binding.btnConfirmCode.setOnClickListener {
            val code = binding.etCodeConfirmation.text.toString().trim()

            if (code.length != 6) {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.invalid_code),
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            if (!code.all { it.isDigit() }) {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.code_must_contain_only_numbers),
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            lifecycleScope.launch {
                val verified = confirmationCodeVM.verifyResetCode(phoneNumber, code)
                if (verified) {
                    val bundle = Bundle().apply {
                        putString("phone", phoneNumber)
                    }
                    findNavController().navigate(
                        R.id.action_confirmationCodeFragment_to_forgotPasswordFragment,
                        bundle
                    )
                } else {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.invalid_or_expired_code),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        binding.tvResendCode.setOnClickListener {
            binding.tvResendCode.isEnabled = false

            lifecycleScope.launch {
                Log.d("ConfirmationCodeFragment", "Resending code for phone: $phoneNumber")
                val success = confirmationPhoneVM.sendResetCode(phoneNumber)
                if (success) {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.code_resent_successfully),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.failed_to_send_code),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                binding.tvResendCode.isEnabled = true
            }
        }
    }

    private fun setupBackPressHandler() {
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            findNavController().navigate(R.id.action_confirmationCodeFragment_to_conformationPhoneFragment)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}