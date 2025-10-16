package com.example.rafiq.presentation.profile

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.asFlow
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import com.example.rafiq.R
import com.example.rafiq.databinding.EditAccountBinding
import com.example.rafiq.databinding.FragmentProfileBinding
import com.example.rafiq.presentation.main.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ProfileFragment : Fragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileVM by viewModels()
    private var imageUri: Uri? = null

    private var dialogBinding: EditAccountBinding? = null

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            // Validate MIME type
            val mimeType = requireContext().contentResolver.getType(uri)
            if (mimeType == "image/jpeg" || mimeType == "image/jpg" || mimeType == "image/png") {
                imageUri = it
                dialogBinding?.imgEditAccount?.let { imgButton ->
                    Glide.with(requireContext())
                        .load(uri)
                        .circleCrop()
                        .placeholder(R.drawable.person)
                        .error(R.drawable.person)
                        .into(imgButton)
                }
            } else {
                Toast.makeText(requireContext(), R.string.invalid_image_format, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        setHasOptionsMenu(true)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupToolbar()
        setupBackPressHandler()
        observeViewModel()
        viewModel.refreshUser()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.profile_menu, menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.profile_edit -> {
                showEditProfileDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun setupToolbar() {
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbarProfile)
        binding.toolbarProfile.setNavigationIcon(R.drawable.ic_menu)
        binding.toolbarProfile.overflowIcon?.setTint(ContextCompat.getColor(requireContext(), R.color.white))
        binding.toolbarProfile.overflowIcon?.setTint(ContextCompat.getColor(requireContext(), R.color.white))
        binding.toolbarProfile.setNavigationOnClickListener {
            val drawerLayout = requireActivity().findViewById<DrawerLayout>(R.id.main)
            drawerLayout?.openDrawer(GravityCompat.START)
        }
    }

    private fun showEditProfileDialog() {
        dialogBinding = EditAccountBinding.inflate(LayoutInflater.from(requireContext()))
        val dialogView = dialogBinding!!.root

        viewModel.user.value?.let { user ->
            dialogBinding?.etNameEditAccount?.setText(user.name)
            dialogBinding?.etPhoneEditAccount?.setText(user.phoneNumber)
            dialogBinding?.etAgeEditAccount?.setText(user.age?.toString() ?: "")
            dialogBinding?.etMacEditAccount?.setText(user.mac)
            dialogBinding?.etPasswordEditAccount?.setText("")

            if (!user.image.isNullOrEmpty() && user.image.startsWith("http")) {
                Glide.with(requireContext())
                    .load(user.image)
                    .circleCrop()
                    .placeholder(R.drawable.person)
                    .error(R.drawable.person)
                    .into(dialogBinding!!.imgEditAccount)
            } else {
                dialogBinding?.imgEditAccount?.setImageResource(R.drawable.person)
            }
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.edit))
            .setView(dialogView)
            .setPositiveButton(getString(R.string.save)) { _, _ ->
                saveProfile()
            }
            .setNegativeButton(getString(R.string.cancel)) { _, _ ->
                dialogBinding = null
                imageUri = null
            }
            .setOnDismissListener {
                dialogBinding = null
                imageUri = null
            }
            .create()

        dialogBinding?.imgEditAccount?.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        dialog.show()
    }

    private fun saveProfile() {
        val name = dialogBinding?.etNameEditAccount?.text.toString().trim().ifEmpty { null }
        val phone = dialogBinding?.etPhoneEditAccount?.text.toString().trim().ifEmpty { null }
        val password = dialogBinding?.etPasswordEditAccount?.text.toString().trim().ifEmpty { null }
        val ageText = dialogBinding?.etAgeEditAccount?.text.toString().trim().ifEmpty { null }
        val mac = dialogBinding?.etMacEditAccount?.text.toString().trim().ifEmpty { null }

        if (name.isNullOrBlank()) {
            Toast.makeText(requireContext(), R.string.name_cannot_be_empty, Toast.LENGTH_SHORT).show()
            return
        }

        if (phone.isNullOrBlank()) {
            Toast.makeText(requireContext(), R.string.phone_number_cannot_be_empty, Toast.LENGTH_SHORT).show()
            return
        }

        // Validate MAC address only if provided
        if (mac != null && !mac.isEmpty() && !isValidMacAddress(mac)) {
            Toast.makeText(requireContext(), R.string.invalid_mac_address_format, Toast.LENGTH_LONG).show()
            return
        }

        val age = ageText?.toIntOrNull()

        // Password validation with Toast
        if (password != null) {
            when {
                password.length < 8 -> {
                    Toast.makeText(requireContext(), R.string.minimum_8_character_password, Toast.LENGTH_SHORT).show()
                    return
                }
                !password.any { it.isUpperCase() } -> {
                    Toast.makeText(requireContext(), R.string.uppercase_required, Toast.LENGTH_SHORT).show()
                    return
                }
                !password.any { it.isLowerCase() } -> {
                    Toast.makeText(requireContext(), R.string.lowercase_required, Toast.LENGTH_SHORT).show()
                    return
                }
                !password.any { !it.isLetterOrDigit() } -> {
                    Toast.makeText(requireContext(), R.string.special_char_required, Toast.LENGTH_SHORT).show()
                    return
                }
            }
        }

        binding.profileProgress.visibility = View.VISIBLE
        viewModel.updateUser(name, phone, password, age, mac, imageUri, requireContext())
    }

    // Add this helper function if not already present
    private fun isValidMacAddress(mac: String): Boolean {
        val macRegex = "^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$".toRegex()
        return macRegex.matches(mac)
    }

    private fun isValidPhoneNumber(phone: String): Boolean {
        return phone.length >= 7 && phone.all { it.isDigit() || it == '+' || it == '-' || it == ' ' }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.user.asFlow().collectLatest { user ->
                Log.d("ProfileFragment", "Flow update received: $user")
                user?.let {
                    binding.nameProfile.text = it.name
                    binding.tvNameInputProfile.text = it.name
                    binding.tvAgeInputProfile.text = it.age?.toString() ?: ""
                    binding.tvPhoneInputProfile.text = it.phoneNumber ?: ""
                    binding.tvMacInputProfile.text = it.mac ?: ""

                    if (!it.image.isNullOrEmpty() && it.image.startsWith("http")) {
                        Glide.with(requireContext())
                            .load(it.image)
                            .circleCrop()
                            .placeholder(R.drawable.person)
                            .error(R.drawable.person)
                            .into(binding.imgProfile)
                    } else {
                        binding.imgProfile.setImageResource(R.drawable.person)
                    }
                }
            }
        }

        viewModel.loading.observe(viewLifecycleOwner) { isLoading ->
            binding.profileProgress.visibility = if (isLoading) View.VISIBLE else View.GONE
        }

        viewModel.error.observe(viewLifecycleOwner) { errorMessage ->
            errorMessage?.let {
                Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }

        viewModel.profileUpdateSuccess.observe(viewLifecycleOwner) { success ->
            if (success) {
                (requireActivity() as? MainActivity)?.updateNavDrawerHeader()
                viewModel.clearProfileUpdateSuccess()
                Toast.makeText(requireContext(), R.string.profile_updated_successfully, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupBackPressHandler() {
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            findNavController().navigate(R.id.action_nav_profile_to_nav_contacts)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        dialogBinding = null
    }
}