package com.example.rafiq.presentation.contacts

import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.telephony.TelephonyManager
import android.util.Log
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.rafiq.R
import com.example.rafiq.data.auth.PrefsManager
import com.example.rafiq.data.local.relations.ContactWithPhoneNumbers
import com.example.rafiq.data.model.contact.ContactRequest
import com.example.rafiq.data.model.phoneNumber.PhoneNumberRequest
import com.example.rafiq.databinding.FragmentContactsBinding
import com.example.rafiq.domain.repo.user.UserRepository
import com.example.rafiq.presentation.main.MainActivity
import com.example.rafiq.presentation.navigation.NavigationHandler
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.system.exitProcess

@AndroidEntryPoint
class ContactsFragment : Fragment() {
    private var _binding: FragmentContactsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ContactsVM by viewModels()
    private lateinit var contactAdapter: ContactsAdapter
    private var imageUri: Uri? = null
    private var currentContactImageView: ImageView? = null

    @Inject lateinit var prefsManager: PrefsManager
    @Inject lateinit var userRepository: UserRepository

    private var isNavigating = false // To prevent multiple navigation attempts

    private lateinit var navigationHandler: NavigationHandler

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val mimeType = requireContext().contentResolver.getType(uri)
            if (mimeType == "image/jpeg" || mimeType == "image/jpg" || mimeType == "image/png") {
                imageUri = it
                currentContactImageView?.let { imageView ->
                    updateImageView(imageView, uri)
                }
            } else {
                Toast.makeText(requireContext(), R.string.invalid_image_format, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private lateinit var callStateReceiver: CallStateReceiver
    private var isEmergencyCallInProgress = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
        callStateReceiver = CallStateReceiver()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        menu.clear()
        inflater.inflate(R.menu.top_menu, menu)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentContactsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        navigationHandler = NavigationHandler(this, userRepository)
        navigationHandler.initialize()

        setupToolbar()
        setupRecyclerView()
        observeViewModel()
        setupFab()
        initiateContactSync()
        setupBackPressHandler()
        setupLottieAnimation()
        startPeriodicUserSync()

        val userId = prefsManager.userId
        if (userId != -1) {
            navigationHandler.startObserving(userId)
            startObservingDangerState(userId)
        }

        val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        requireActivity().registerReceiver(callStateReceiver, filter)

        // Request READ_PHONE_STATE permission if not granted
        requestPermissions(arrayOf(android.Manifest.permission.READ_PHONE_STATE), 1)
    }

    override fun onResume() {
        super.onResume()
        Log.d("ContactsFragment", "Fragment resumed")
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                userRepository.fetchCurrentUser()
            } catch (e: Exception) {
                Log.e("ContactsFragment", "Error fetching current user on resume: ${e.message}")
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Log.d("ContactsFragment", "READ_PHONE_STATE permission granted")
        } else {
            Log.w("ContactsFragment", "READ_PHONE_STATE permission denied")
            Toast.makeText(requireContext(),
                getString(R.string.permission_denied), Toast.LENGTH_SHORT).show()
        }
    }

    private fun startObservingDangerState(userId: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            userRepository.userDao.observeIsDanger(userId).collect { isDanger ->
                if (isDanger == true && !isNavigating && !isEmergencyCallInProgress) {
                    isNavigating = true // Prevent multiple triggers
                    isEmergencyCallInProgress = true
                    Log.d("ContactsFragment", "is_danger is true, initiating emergency calls")
                    try {
                        // Set up the callback to stop the loop
                        callStateReceiver.onCallAnswered = {
                            isEmergencyCallInProgress = false
                            viewLifecycleOwner.lifecycleScope.launch {
                                userRepository.syncDangerState(userId, false) // Reset is_danger
                                Toast.makeText(requireContext(),
                                    getString(R.string.emergency_call_answered_process_stopped), Toast.LENGTH_SHORT).show()
                            }
                        }

                        // Start emergency calls
                        startEmergencyCalls(userId)
                        if (isEmergencyCallInProgress) {
                            userRepository.syncDangerState(userId, false) // Reset if no answer
                            Toast.makeText(requireContext(),
                                getString(R.string.emergency_calls_completed), Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        Log.e("ContactsFragment", "Error handling danger state: ${e.message}")
                        Toast.makeText(requireContext(),
                            getString(R.string.failed_to_initiate_emergency_calls), Toast.LENGTH_SHORT).show()
                    } finally {
                        isNavigating = false
                        isEmergencyCallInProgress = false
                        callStateReceiver.onCallAnswered = null // Clear callback
                    }
                }
            }
        }
    }

    private suspend fun startEmergencyCalls(userId: Int) {
        val emergencyContacts = viewModel.getEmergencyContacts(userId)
        if (emergencyContacts.isEmpty()) {
            Log.w("ContactsFragment", "No emergency contacts found for userId: $userId")
            Toast.makeText(requireContext(),
                getString(R.string.no_emergency_contacts_available), Toast.LENGTH_SHORT).show()
            return
        }

        for (index in emergencyContacts.indices) {
            if (!isEmergencyCallInProgress) break // Stop if a call was answered

            val contact = emergencyContacts[index]
            for (phone in contact.phoneNumbers) {
                if (!isEmergencyCallInProgress) break // Stop if a call was answered

                val intent = Intent(Intent.ACTION_DIAL).apply {
                    data = Uri.parse("tel:${phone.phoneNumber}")
                }
                startActivity(intent)
                Log.d("ContactsFragment", "Dialing ${phone.phoneNumber}")

                // Wait for a response or timeout (e.g., 20 seconds)
                delay(20000L)
                if (!isEmergencyCallInProgress) break
                delay(5000L) // Additional delay between phone numbers
            }
            if (index < emergencyContacts.size - 1 && isEmergencyCallInProgress) delay(5000L) // Delay between contacts
        }
    }

    private fun startPeriodicUserSync() {
        viewLifecycleOwner.lifecycleScope.launch {
            while (true) {
                try {
                    userRepository.fetchCurrentUser() // Fetch latest user data from API
                } catch (e: Exception) {
                    Log.e("ContactsFragment", "Error fetching current user: ${e.message}")
                }
                delay(3000) // Wait 30 seconds before the next fetch
            }
        }
    }

    private fun setupLottieAnimation() {
        try {
            binding.lottieAnimation.setFailureListener { throwable ->
                Log.e("ContactsFragment", "Lottie animation failed: ${throwable.message}")
                binding.lottieAnimation.isVisible = false
                Toast.makeText(requireContext(), R.string.lottie_animation_error, Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e("ContactsFragment", "Error setting up Lottie animation: ${e.message}")
            binding.lottieAnimation.isVisible = false
            Toast.makeText(requireContext(), R.string.lottie_animation_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun initiateContactSync() {
        val userId = viewModel.getCurrentUserId()
        if (prefsManager.isFirstLaunch || !isRecentlySynced()) {
            viewModel.loadContacts(userId)
            prefsManager.isFirstLaunch = false
        } else {
            viewModel.loadContacts(userId)
        }
    }

    private fun isRecentlySynced(): Boolean {
        val lastSyncTime = prefsManager.lastSyncTime ?: 0L
        val currentTime = System.currentTimeMillis()
        return (currentTime - lastSyncTime) < 5 * 60 * 1000
    }

    private fun setupRecyclerView() {
        contactAdapter = ContactsAdapter(viewModel).apply {
            onEditClick = { contact ->
                showEditContactDialog(contact)
            }
        }
        binding.rvContacts.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = contactAdapter
            setHasFixedSize(true)
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.contacts.collect { contacts ->
                        Log.d("ContactsFragment", "Submitting contacts to adapter: $contacts")
                        contactAdapter.submitList(contacts.toList())
                    }
                }

                launch {
                    viewModel.isListEmpty.collect { isEmpty ->
                        binding.lottieAnimation.isVisible = isEmpty
                        binding.rvContacts.isVisible = !isEmpty
                    }
                }

                launch {
                    viewModel.isLoading.collect { isLoading ->
                        Log.d("ContactsFragment", "isLoading: $isLoading")
                        binding.contactsProgressBar.isVisible = isLoading
                    }
                }

                launch {
                    viewModel.saveContactState.collect { state ->
                        when (state) {
                            is ContactsVM.SaveContactState.Success -> {
                                Toast.makeText(
                                    requireContext(),
                                    R.string.contact_saved_successfully,
                                    Toast.LENGTH_SHORT
                                ).show()
                                viewModel.clearSaveContactState()
                            }
                            is ContactsVM.SaveContactState.Error -> {
                                Toast.makeText(
                                    requireContext(),
                                    getErrorMessage(state.message),
                                    Toast.LENGTH_SHORT
                                ).show()
                                viewModel.clearSaveContactState()
                            }
                            else -> {}
                        }
                    }
                }

                launch {
                    viewModel.updateContactState.collect { state ->
                        when (state) {
                            is ContactsVM.UpdateContactState.Success -> {
                                Toast.makeText(
                                    requireContext(),
                                    R.string.contact_updated_successfully,
                                    Toast.LENGTH_SHORT
                                ).show()
                                viewModel.clearUpdateContactState()
                            }
                            is ContactsVM.UpdateContactState.Error -> {
                                Toast.makeText(
                                    requireContext(),
                                    getErrorMessage(state.message),
                                    Toast.LENGTH_SHORT
                                ).show()
                                viewModel.clearUpdateContactState()
                            }
                            else -> {}
                        }
                    }
                }

                launch {
                    viewModel.errorMessage.collect { error ->
                        error?.let {
                            Toast.makeText(
                                requireContext(),
                                getErrorMessage(it),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }
    }

    private fun getErrorMessage(error: String): String {
        return when {
            error == "No user logged in" -> getString(R.string.please_log_in_to_view_contacts)
            error.startsWith("Error loading contacts") -> getString(R.string.error_loading_contacts, error.substringAfter(": "))
            error.startsWith("Sync error") -> getString(R.string.sync_error, error.substringAfter(": "))
            error == "Failed to save contact" -> getString(R.string.failed_to_save_contact)
            error == "Failed to update contact" -> getString(R.string.failed_to_update_contact)
            error == "Unknown error" -> getString(R.string.unknown_error)
            error.startsWith("Error clearing data") -> getString(R.string.error_clearing_data, error.substringAfter(": "))
            error.startsWith("Error deleting contact") -> getString(R.string.error_deleting_contact, error.substringAfter(": "))
            error == "Failed to delete contact" -> getString(R.string.failed_to_delete_contact)
            else -> error
        }
    }

    private fun setupFab() {
        binding.fab.setOnClickListener {
            showAddContactDialog()
        }
    }

    private fun updateImageView(imageView: ImageView, uri: Uri) {
        try {
            Glide.with(requireContext())
                .load(uri)
                .circleCrop()
                .into(imageView)
        } catch (e: Exception) {
            Log.e("ContactsFragment", "Error loading image", e)
            imageView.setImageResource(R.drawable.person)
        }
    }

    private fun showAddContactDialog() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.add_contact, null)
        val phoneNumbersContainer = dialogView.findViewById<LinearLayout>(R.id.phone_numbers_container_add_contact)
        val btnAddPhone = dialogView.findViewById<MaterialButton>(R.id.btn_add_phone_add_contact)
        val contactImage = dialogView.findViewById<ImageView>(R.id.img_add_contact)

        currentContactImageView = contactImage
        Glide.with(requireContext())
            .load(R.drawable.person)
            .circleCrop()
            .into(contactImage)

        addPhoneNumberField(phoneNumbersContainer)

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.add_new_contact))
            .setView(dialogView)
            .setPositiveButton(getString(R.string.save)) { _, _ ->
                saveContact(dialogView, phoneNumbersContainer)
            }
            .setNegativeButton(getString(R.string.cancel)) { _, _ ->
                imageUri = null
                currentContactImageView = null
            }
            .setOnDismissListener {
                imageUri = null
                currentContactImageView = null
            }
            .create()

        contactImage.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        btnAddPhone.setOnClickListener {
            addPhoneNumberField(phoneNumbersContainer)
        }

        dialog.show()
    }

    private fun showEditContactDialog(contactWithPhones: ContactWithPhoneNumbers) {
        val contact = contactWithPhones.contact
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.edit_contact, null)
        val phoneNumbersContainer = dialogView.findViewById<LinearLayout>(R.id.phone_numbers_container_edit_contact)
        val btnAddPhone = dialogView.findViewById<MaterialButton>(R.id.btn_add_phone_edit_contact)
        val contactImage = dialogView.findViewById<ImageButton>(R.id.img_edit_contact)
        val nameEditText = dialogView.findViewById<TextInputEditText>(R.id.et_name_edit_contact)
        val relationshipEditText = dialogView.findViewById<TextInputEditText>(R.id.et_relationship_edit_contact)
        val emergencySwitch = dialogView.findViewById<Switch>(R.id.switch_emergency_edit_contact)

        currentContactImageView = contactImage

        nameEditText.setText(contact.name)
        relationshipEditText.setText(contact.relationship)
        emergencySwitch.isChecked = contact.isEmergency
        imageUri = if (contact.image?.startsWith("http") == true) Uri.parse(contact.image) else null

        if (contact.image?.startsWith("http") == true) {
            Glide.with(requireContext())
                .load(contact.image)
                .circleCrop()
                .into(contactImage)
        } else {
            Glide.with(requireContext())
                .load(R.drawable.person)
                .circleCrop()
                .into(contactImage)
        }

        contactWithPhones.phoneNumbers.forEach { phone ->
            val phoneField = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_phone_number, phoneNumbersContainer, false)
            val phoneEditText = phoneField.findViewById<TextInputEditText>(R.id.et_phone_number_contact)
            phoneEditText.setText(phone.phoneNumber)
            phoneEditText.tag = Pair(phone.id, contact.id)
            phoneField.findViewById<ImageButton>(R.id.btn_remove_phone_contact).setOnClickListener {
                if (phoneNumbersContainer.childCount > 1) {
                    phoneNumbersContainer.removeView(phoneField)
                } else {
                    Toast.makeText(
                        requireContext(),
                        R.string.at_least_one_phone_number_required,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            phoneNumbersContainer.addView(phoneField)
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.edit_contact))
            .setView(dialogView)
            .setPositiveButton(getString(R.string.save)) { _, _ ->
                updateContact(contact.id, dialogView, phoneNumbersContainer)
            }
            .setNegativeButton(getString(R.string.cancel)) { _, _ ->
                imageUri = null
                currentContactImageView = null
            }
            .setOnDismissListener {
                imageUri = null
                currentContactImageView = null
            }
            .create()

        contactImage.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        btnAddPhone.setOnClickListener {
            addPhoneNumberField(phoneNumbersContainer, contact.id)
        }

        dialog.show()
    }

    private fun addPhoneNumberField(container: LinearLayout, contactId: Int? = null) {
        val phoneField = LayoutInflater.from(requireContext())
            .inflate(R.layout.item_phone_number, container, false)

        val phoneEditText = phoneField.findViewById<TextInputEditText>(R.id.et_phone_number_contact)
        if (contactId != null) {
            phoneEditText.tag = Pair(null, contactId)
        }

        phoneField.findViewById<ImageButton>(R.id.btn_remove_phone_contact).setOnClickListener {
            if (container.childCount > 1) {
                container.removeView(phoneField)
            } else {
                Toast.makeText(
                    requireContext(),
                    R.string.at_least_one_phone_number_required,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        container.addView(phoneField)
    }

    private fun saveContact(dialogView: View, phoneNumbersContainer: LinearLayout) {
        val userId = prefsManager.userId.takeIf { it != -1 } ?: run {
            Toast.makeText(requireContext(), R.string.please_login_again, Toast.LENGTH_SHORT).show()
            return
        }

        val name = dialogView.findViewById<TextInputEditText>(R.id.et_name_add_contact)?.text?.toString() ?: ""
        val relationship = dialogView.findViewById<TextInputEditText>(R.id.et_relationship_add_contact)?.text?.toString() ?: ""
        val isEmergency = dialogView.findViewById<Switch>(R.id.switch_emergency_add_contact)?.isChecked ?: false

        if (name.isBlank() || relationship.isBlank()) {
            Toast.makeText(requireContext(), R.string.please_fill_all_required_fields, Toast.LENGTH_SHORT).show()
            return
        }

        val phoneNumbers = mutableListOf<PhoneNumberRequest>()
        for (i in 0 until phoneNumbersContainer.childCount) {
            val phoneField = phoneNumbersContainer.getChildAt(i)
            val phoneNumber = phoneField.findViewById<TextInputEditText>(R.id.et_phone_number_contact)?.text?.toString()

            if (phoneNumber.isNullOrBlank()) {
                Toast.makeText(requireContext(), R.string.please_fill_all_phone_numbers, Toast.LENGTH_SHORT).show()
                return
            }
            phoneNumbers.add(PhoneNumberRequest(phone_number = phoneNumber))
        }

        val contactRequest = ContactRequest(
            user_id = userId,
            name = name,
            relationship = relationship,
            is_emergency = isEmergency,
            image = imageUri?.toString() ?: "",
            phone_numbers = phoneNumbers
        )

        viewModel.saveContact(contactRequest, requireContext())
        imageUri = null
        currentContactImageView = null
    }

    private fun updateContact(contactId: Int, dialogView: View, phoneNumbersContainer: LinearLayout) {
        val userId = prefsManager.userId.takeIf { it != -1 } ?: run {
            Toast.makeText(requireContext(), R.string.please_login_again, Toast.LENGTH_SHORT).show()
            return
        }

        val name = dialogView.findViewById<TextInputEditText>(R.id.et_name_edit_contact)?.text?.toString() ?: ""
        val relationship = dialogView.findViewById<TextInputEditText>(R.id.et_relationship_edit_contact)?.text?.toString() ?: ""
        val isEmergency = dialogView.findViewById<Switch>(R.id.switch_emergency_edit_contact)?.isChecked ?: false

        if (name.isBlank() || relationship.isBlank()) {
            Toast.makeText(requireContext(), R.string.please_fill_all_required_fields, Toast.LENGTH_SHORT).show()
            return
        }

        val phoneNumbers = mutableListOf<PhoneNumberRequest>()
        for (i in 0 until phoneNumbersContainer.childCount) {
            val phoneField = phoneNumbersContainer.getChildAt(i)
            val phoneEditText = phoneField.findViewById<TextInputEditText>(R.id.et_phone_number_contact)
            val phoneNumber = phoneEditText.text?.toString()

            if (phoneNumber.isNullOrBlank()) {
                Toast.makeText(requireContext(), R.string.please_fill_all_phone_numbers, Toast.LENGTH_SHORT).show()
                return
            }

            val tag = phoneEditText.tag as? Pair<Int?, Int?>
            val phoneId = tag?.first

            phoneNumbers.add(
                PhoneNumberRequest(
                    id = phoneId,
                    contact_id = contactId,
                    phone_number = phoneNumber
                )
            )
        }

        val contactRequest = ContactRequest(
            user_id = userId,
            name = name,
            relationship = relationship,
            is_emergency = isEmergency,
            image = imageUri?.toString() ?: "",
            phone_numbers = phoneNumbers
        )

        Log.d("ContactsFragment", "Updating contact $contactId with request: $contactRequest")
        viewModel.updateContact(contactId, contactRequest, requireContext())
        imageUri = null
        currentContactImageView = null
    }

    private fun performLogout() {
        prefsManager.clearAuthData()
        viewModel.clearLocalData()
        findNavController().navigate(R.id.action_nav_contacts_to_entryActivity, null, navOptions {
            popUpTo(R.id.main_nav_graph) { inclusive = true }
        })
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

    private fun setupToolbar() {
        val activity = requireActivity() as AppCompatActivity
        activity.setSupportActionBar(binding.toolbar)

        // Set title if needed
        binding.toolbar.title = "Visionary"

        // Set white hamburger icon manually
        binding.toolbar.setNavigationIcon(R.drawable.ic_menu) // VectorDrawable preferred

        // Tint it white (in case your icon isn't pre-tinted)
        binding.toolbar.navigationIcon?.setTint(ContextCompat.getColor(requireContext(), R.color.white))

        // Tint overflow menu (3 dots) if any
        binding.toolbar.overflowIcon?.setTint(ContextCompat.getColor(requireContext(), R.color.white))

        // Handle menu clicks
        binding.toolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.logout -> {
                    performLogout()
                    true
                }
                else -> false
            }
        }

        // Handle navigation icon click
        binding.toolbar.setNavigationOnClickListener {
            (requireActivity() as MainActivity).binding.main.open() // Open drawer or handle manually
        }
    }


    override fun onDestroyView() {
        super.onDestroyView()
        requireActivity().unregisterReceiver(callStateReceiver)
        navigationHandler.cleanup()
        _binding = null
    }
}