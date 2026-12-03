package com.vendofacil.app.di

import androidx.room.Room
import com.vendofacil.app.BuildConfig
import com.vendofacil.app.auth.GoogleSignIn
import com.vendofacil.app.data.images.ImageStore
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.remote.SupabaseApi
import com.vendofacil.app.data.repo.AccessRepository
import com.vendofacil.app.data.repo.AuthRepository
import com.vendofacil.app.data.repo.BusinessRepository
import com.vendofacil.app.data.repo.ExportRepository
import com.vendofacil.app.data.repo.PushRepository
import com.vendofacil.app.data.session.FirstRun
import com.vendofacil.app.data.repo.CatalogRepository
import com.vendofacil.app.data.repo.SalesRepository
import com.vendofacil.app.data.repo.SettingsRepository
import com.vendofacil.app.data.repo.RoleRepository
import com.vendofacil.app.data.repo.ClientRepository
import com.vendofacil.app.data.repo.OwnerRepository
import com.vendofacil.app.data.repo.BillingRepository
import com.vendofacil.app.ui.agenda.AgendaViewModel
import com.vendofacil.app.ui.agenda.NewAppointmentViewModel
import com.vendofacil.app.ui.business.BookingSettingsViewModel
import com.vendofacil.app.ui.client.BookViewModel
import com.vendofacil.app.ui.client.ClientViewModel
import com.vendofacil.app.ui.client.DirectoryViewModel
import com.vendofacil.app.ui.clients.ClientDetailViewModel
import com.vendofacil.app.ui.clients.ClientsViewModel
import com.vendofacil.app.ui.plans.PlansViewModel
import com.vendofacil.app.ui.promotions.PromotionsViewModel
import com.vendofacil.app.ui.role.RoleViewModel
import com.vendofacil.app.ui.staff.StaffViewModel
import com.vendofacil.app.data.session.DeviceIds
import com.vendofacil.app.data.session.SessionStore
import com.vendofacil.app.data.sync.NetworkMonitor
import com.vendofacil.app.data.sync.SyncEngine
import com.vendofacil.app.data.sync.SyncScheduler
import com.vendofacil.app.ui.business.BusinessViewModel
import com.vendofacil.app.ui.business.HoursViewModel
import com.vendofacil.app.ui.history.HistoryViewModel
import com.vendofacil.app.ui.notifications.NotificationsViewModel
import com.vendofacil.app.ui.login.LoginViewModel
import com.vendofacil.app.ui.login.RestoreViewModel
import com.vendofacil.app.ui.main.AppViewModel
import com.vendofacil.app.ui.products.ProductEditViewModel
import com.vendofacil.app.ui.products.ProductsViewModel
import com.vendofacil.app.ui.sell.SellViewModel
import com.vendofacil.app.ui.settings.SettingsViewModel
import com.vendofacil.app.ui.stats.StatsViewModel
import com.vendofacil.app.ui.subscription.SubscriptionViewModel
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import java.util.concurrent.TimeUnit

val appModule = module {
    single { Json { ignoreUnknownKeys = true; explicitNulls = true; encodeDefaults = true } }
    single {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }
    single {
        Room.databaseBuilder(androidContext(), AppDatabase::class.java, "vendofacil.db").build()
    }
    single { SessionStore(androidContext(), get()) }
    single { DeviceIds(androidContext()) }
    single { SupabaseApi(get(), BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY, get(), get()) }
    single { ImageStore(androidContext()) }
    single { SyncScheduler(androidContext()) }
    single { NetworkMonitor(androidContext()) }
    single { SyncEngine(androidContext(), get(), get(), get(), get(), get()) }
    single { GoogleSignIn(BuildConfig.GOOGLE_WEB_CLIENT_ID) }

    single { PushRepository(androidContext(), get(), get(), get()) }
    single { FirstRun(androidContext()) }
    single { AuthRepository(get(), get(), get(), get(), get(), get(), get()) }
    single { BusinessRepository(get(), get(), get(), get()) }
    single { ExportRepository(androidContext(), get()) }
    single { AccessRepository(get(), get(), get()) }
    single { CatalogRepository(get(), get(), get()) }
    single { SalesRepository(get(), get(), get()) }
    single { SettingsRepository(get(), get()) }
    single { RoleRepository(get(), get()) }
    single { ClientRepository(androidContext(), get(), get(), get()) }
    single { OwnerRepository(get(), get(), get()) }
    single { BillingRepository(get(), get(), get()) }

    viewModel { AppViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { LoginViewModel(get(), get(), get(), get()) }
    viewModel { RestoreViewModel(get(), get(), get()) }
    viewModel { SubscriptionViewModel(get(), get()) }
    viewModel { SellViewModel(get(), get(), get(), get(), get()) }
    viewModel { ProductsViewModel(get(), get()) }
    viewModel { ProductEditViewModel(get()) }
    viewModel { HistoryViewModel(get(), get()) }
    viewModel { StatsViewModel(get(), get(), get()) }
    viewModel { SettingsViewModel(get(), get(), get(), get(), get(), get(), get()) }
    viewModel { BusinessViewModel(get()) }
    viewModel { HoursViewModel(get()) }
    viewModel { NotificationsViewModel(get(), get()) }
    viewModel { BookingSettingsViewModel(get()) }
    viewModel { RoleViewModel(get()) }
    viewModel { AgendaViewModel(get(), get()) }
    viewModel { NewAppointmentViewModel(get(), get(), get()) }
    viewModel { ClientsViewModel(get()) }
    viewModel { ClientDetailViewModel(get()) }
    viewModel { StaffViewModel(get(), get()) }
    viewModel { PlansViewModel(get()) }
    viewModel { PromotionsViewModel(get()) }
    viewModel { ClientViewModel(get()) }
    viewModel { DirectoryViewModel(get()) }
    viewModel { BookViewModel(get()) }
}
