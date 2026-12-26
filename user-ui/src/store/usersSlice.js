import { createAsyncThunk, createSlice } from '@reduxjs/toolkit';
import { userApi } from '../api/userApi';

// 1. Async Thunk: Loads Countries, States, and Languages in parallel
export const fetchReferenceData = createAsyncThunk(
    'users/fetchReferenceData',
    async (_, { rejectWithValue }) => {
        try {
            const [countriesRes, statesRes, languagesRes] = await Promise.all([
                userApi.getCountries(),
                userApi.getStates(),
                userApi.getLanguages(),
            ]);
            return {
                countries: countriesRes.data || [],
                states: statesRes.data || [],
                languages: languagesRes.data || [],
            };
        } catch (err) {
            return rejectWithValue(err.message || 'Failed to load reference data');
        }
    }
);

// 2. Async Thunk: Submits Registration Form to POST /api/v1/users
export const registerNewUser = createAsyncThunk(
    'users/registerNewUser',
    async (formData, { rejectWithValue }) => {
        try {
            const res = await userApi.registerUser(formData);
            return res; // { status: "SUCCESS", message: "...", data: UserSummaryResponse }
        } catch (err) {
            return rejectWithValue({
                message: err.message || 'Registration failed',
                fieldErrors: err.fieldErrors || {},
            });
        }
    }
);

// 3. Slice: Central State + Reducers for the Registration Flow
const usersSlice = createSlice({
    name: 'users',
    initialState: {
        countries: [],
        states: [],
        languages: [],
        loadingRefs: false,
        submitting: false,
        registeredSummary: null,
        successMessage: '',
        errorMessage: '',
        fieldErrors: {},
    },
    reducers: {
        clearFormFeedback: (state) => {
            state.successMessage = '';
            state.errorMessage = '';
            state.fieldErrors = {};
            state.registeredSummary = null;
        },
        clearFieldError: (state, action) => {
            const field = action.payload;
            if (state.fieldErrors[field]) {
                delete state.fieldErrors[field];
            }
        },
    },
    extraReducers: (builder) => {
        builder
            .addCase(fetchReferenceData.pending, (state) => {
                state.loadingRefs = true;
                state.errorMessage = '';
            })
            .addCase(fetchReferenceData.fulfilled, (state, action) => {
                state.loadingRefs = false;
                state.countries = action.payload.countries;
                state.states = action.payload.states;
                state.languages = action.payload.languages;
            })
            .addCase(fetchReferenceData.rejected, (state, action) => {
                state.loadingRefs = false;
                state.errorMessage = action.payload;
            })
            .addCase(registerNewUser.pending, (state) => {
                state.submitting = true;
                state.successMessage = '';
                state.errorMessage = '';
                state.fieldErrors = {};
            })
            .addCase(registerNewUser.fulfilled, (state, action) => {
                state.submitting = false;
                state.successMessage = action.payload.message;
                state.registeredSummary = action.payload.data;
            })
            .addCase(registerNewUser.rejected, (state, action) => {
                state.submitting = false;
                state.errorMessage = action.payload?.message || 'Registration failed';
                state.fieldErrors = action.payload?.fieldErrors || {};
            });
    },
});

export const { clearFormFeedback, clearFieldError } = usersSlice.actions;
export default usersSlice.reducer;
