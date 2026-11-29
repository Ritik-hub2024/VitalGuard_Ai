package com.example.data

import android.content.Context
import com.example.R
import com.example.data.repository.AlertDataSource
import com.example.data.repository.PatientDataSource
import com.example.data.repository.ThresholdDataSource
import com.example.data.repository.UserAuthDataSource
import com.example.data.repository.VitalRepository
import com.example.data.repository.VitalSignsDataSource
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Compatibility facade delegating directly to [VitalRepository] so existing tests
 * and callers keep working without duplicating Firestore business logic.
 */
class VitalGuardRepository(
  val vitalRepository: VitalRepository
) : UserAuthDataSource by vitalRepository,
  PatientDataSource by vitalRepository,
  VitalSignsDataSource by vitalRepository,
  AlertDataSource by vitalRepository,
  ThresholdDataSource by vitalRepository {

  constructor(
    db: FirebaseFirestore,
    auth: FirebaseAuth = Firebase.auth
  ) : this(vitalRepository = VitalRepository(db, auth))

  constructor(context: Context) : this(
    db = FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  val users: UserAuthDataSource get() = vitalRepository.users
  val patients: PatientDataSource get() = vitalRepository.patients
  val vitals: VitalSignsDataSource get() = vitalRepository.vitals
  val alerts: AlertDataSource get() = vitalRepository.alerts
  val thresholds: ThresholdDataSource get() = vitalRepository.thresholds

  suspend fun seedSyntheticDemoWorkspace(actorName: String) {
    vitalRepository.seedSyntheticDemoWorkspace(actorName)
  }
}
