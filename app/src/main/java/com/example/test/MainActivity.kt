package com.example.test

import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.appcompat.widget.SwitchCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.test.databinding.ActivityMainBinding
import java.util.Locale
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var meds: MutableList<Medication> = mutableListOf()
    private lateinit var adapter: MedAdapter

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Nothing to do on grant/deny; the dialog flow still works.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ReminderManager.createChannel(this)
        requestNotificationPermissionIfNeeded()

        adapter = MedAdapter()
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter

        binding.fab.setOnClickListener { showMedDialog(null) }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    @Suppress("NotifyDataSetChanged") // full reload on resume; a diff would be overkill here
    private fun refresh() {
        meds = MedicationStore.load(this)
        adapter.notifyDataSetChanged()
        binding.emptyView.visibility = if (meds.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showMedDialog(existing: Medication?) {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_medication, null)
        val nameEdit = view.findViewById<EditText>(R.id.editName)
        val doseEdit = view.findViewById<EditText>(R.id.editDose)
        val timeButton = view.findViewById<Button>(R.id.timeButton)
        val reminderSwitch = view.findViewById<SwitchCompat>(R.id.reminderSwitch)

        var hour = 8
        var minute = 0
        var remindersOn = true

        if (existing != null) {
            nameEdit.setText(existing.name)
            doseEdit.setText(existing.dose)
            val parts = existing.time.split(":")
            hour = parts.getOrNull(0)?.toIntOrNull() ?: 8
            minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
            remindersOn = existing.remindersEnabled
        }
        timeButton.text = String.format(Locale.US, "%02d:%02d", hour, minute)
        reminderSwitch.isChecked = remindersOn

        timeButton.setOnClickListener {
            TimePickerDialog(
                this,
                { _, h, m ->
                    hour = h
                    minute = m
                    timeButton.text = String.format(Locale.US, "%02d:%02d", hour, minute)
                },
                hour, minute, true
            ).show()
        }

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Add medication" else "Edit medication")
            .setView(view)
            .setPositiveButton("Save") { _, _ ->
                val name = nameEdit.text.toString().trim()
                if (name.isEmpty()) {
                    AlertDialog.Builder(this).setMessage("Please enter a name.").show()
                    return@setPositiveButton
                }
                val time = String.format(Locale.US, "%02d:%02d", hour, minute)
                val dose = doseEdit.text.toString().trim()
                if (existing == null) {
                    val med = Medication(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        dose = dose,
                        time = time,
                        remindersEnabled = reminderSwitch.isChecked
                    )
                    meds.add(med)
                    if (med.remindersEnabled) ReminderManager.schedule(this, med)
                } else {
                    val idx = meds.indexOfFirst { it.id == existing.id }
                    if (idx >= 0) {
                        val updated = existing.copy(
                            name = name,
                            dose = dose,
                            time = time,
                            remindersEnabled = reminderSwitch.isChecked
                        )
                        meds[idx] = updated
                        ReminderManager.schedule(this, updated)
                    }
                }
                MedicationStore.save(this, meds)
                refresh()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteMed(med: Medication) {
        AlertDialog.Builder(this)
            .setTitle("Delete ${med.name}?")
            .setMessage("This will also cancel its reminders.")
            .setPositiveButton("Delete") { _, _ ->
                meds.removeAll { it.id == med.id }
                ReminderManager.cancel(this, med)
                MedicationStore.save(this, meds)
                refresh()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun markTaken(med: Medication, taken: Boolean) {
        val idx = meds.indexOfFirst { it.id == med.id }
        if (idx < 0) return
        val updated = med.copy(lastTakenDate = if (taken) MedicationStore.today() else null)
        meds[idx] = updated
        MedicationStore.save(this, meds)
        adapter.notifyItemChanged(idx)
        val nm = getSystemService(android.app.NotificationManager::class.java) ?: return
        nm.cancel(med.id.hashCode())
        val builder = androidx.core.app.NotificationCompat.Builder(this, ReminderManager.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(
                if (taken) "${med.name} — marked as taken" else "${med.name} — unmarked"
            )
            .setContentText(if (taken) "Nice, you're done for today." else "Marked back to not taken.")
            .setAutoCancel(true)
        nm.notify(med.id.hashCode() + 2, builder.build())
    }

    inner class MedAdapter : RecyclerView.Adapter<MedAdapter.VH>() {

        // Read the activity's list live, so refresh() always shows current data.
        private val meds: List<Medication>
            get() = this@MainActivity.meds

        inner class VH(val v: View) : RecyclerView.ViewHolder(v) {
            val name: TextView = v.findViewById(R.id.name)
            val dose: TextView = v.findViewById(R.id.dose)
            val time: TextView = v.findViewById(R.id.time)
            val switch: SwitchCompat = v.findViewById(R.id.reminderSwitch)
            val takeButton: Button = v.findViewById(R.id.takeButton)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_medication, parent, false))

        override fun getItemCount(): Int = meds.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val med = meds[position]
            val taken = med.isTakenToday(MedicationStore.today())
            holder.name.text = med.name
            holder.dose.text = med.dose.ifBlank { "" }
            holder.time.text = getString(R.string.time_label, med.time)
            holder.switch.setOnCheckedChangeListener(null)
            holder.switch.isChecked = med.remindersEnabled
            holder.takeButton.text = if (taken) "Taken ✓" else "Take now"
            holder.takeButton.setOnClickListener { markTaken(med, !taken) }
            holder.switch.setOnCheckedChangeListener { _, isChecked ->
                val idx = meds.indexOfFirst { it.id == med.id }
                if (idx < 0) return@setOnCheckedChangeListener
                val updated = med.copy(remindersEnabled = isChecked)
                this@MainActivity.meds[idx] = updated
                MedicationStore.save(this@MainActivity, meds)
                ReminderManager.schedule(this@MainActivity, updated)
            }
            holder.itemView.setOnLongClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle(med.name)
                    .setItems(arrayOf("Edit", "Delete")) { _, which ->
                        if (which == 0) showMedDialog(med) else deleteMed(med)
                    }
                    .show()
                true
            }
        }
    }
}
