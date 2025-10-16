package com.example.rafiq.presentation.confirmation_phone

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
import com.example.rafiq.databinding.FragmentConformationPhoneBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ConfirmationPhoneFragment : Fragment() {
    private var _binding: FragmentConformationPhoneBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ConfirmationPhoneVM by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentConformationPhoneBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListener()
        setupBackPressHandler()
    }

    private fun setupListener() {
        binding.btnGetCode.setOnClickListener {
            val phone = binding.etPhoneConfirmation.text.toString().trim()

            if (phone.length != 11 || !phone.all { it.isDigit() }) {
                binding.containerPhoneConfirmationPhone.error = getString(R.string.invalid_phone_format)
                return@setOnClickListener
            }

            binding.containerPhoneConfirmationPhone.error = null

            lifecycleScope.launch {
                val success = viewModel.sendResetCode(phone)
                if (success) {
                    val bundle = Bundle().apply {
                        putString("phone", phone)
                    }
                    findNavController().navigate(
                        R.id.action_conformationPhoneFragment_to_confirmationCodeFragment,
                        bundle
                    )
                } else {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.failed_to_send_code),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun setupBackPressHandler() {
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            findNavController().navigate(R.id.action_conformationPhoneFragment_to_logInFragment)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}