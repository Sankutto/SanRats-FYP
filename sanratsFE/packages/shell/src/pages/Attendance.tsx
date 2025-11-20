import React, { useEffect, useState } from 'react';
import { Clock, MapPin } from 'lucide-react';
import { Card, Button, Badge } from '../components/UI';
import { attendanceService } from '../services/api';
import type { AttendanceRecord } from '@sanrats/types';
import { formatDate } from '@sanrats/utils';

const Attendance: React.FC = () => {
  const [records, setRecords] = useState<AttendanceRecord[]>([]);
  const [loading, setLoading] = useState(true);
  const [todayRecord, setTodayRecord] = useState<AttendanceRecord | null>(null);

  useEffect(() => {
    loadRecords();
  }, []);

  const loadRecords = async () => {
    try {
      setLoading(true);
      const data = await attendanceService.getAll();
      setRecords(data);

      const today = new Date().toISOString().split('T')[0];
      const todaysRecord = data.find((r) => r.date === today && !r.checkOut);
      setTodayRecord(todaysRecord || null);
    } catch (error) {
      console.error('Failed to load attendance:', error);
    } finally {
      setLoading(false);
    }
  };

  const handleCheckIn = async () => {
    try {
      await attendanceService.checkIn({ location: 'Office' });
      await loadRecords();
    } catch (error) {
      console.error('Check-in failed:', error);
    }
  };

  const handleCheckOut = async () => {
    if (todayRecord) {
      try {
        await attendanceService.checkOut(todayRecord.id, {});
        await loadRecords();
      } catch (error) {
        console.error('Check-out failed:', error);
      }
    }
  };

  const getStatusVariant = (status: AttendanceRecord['status']) => {
    const variants: Record<AttendanceRecord['status'], 'success' | 'warning' | 'error' | 'gray' | 'primary'> = {
      present: 'success',
      late: 'warning',
      absent: 'error',
      'half-day': 'warning',
      wfh: 'primary',
    };
    return variants[status];
  };

  return (
    <div>
      <div className="mb-6">
        <h1 className="text-3xl font-bold text-gray-900">Attendance</h1>
        <p className="text-gray-600 mt-1">Track your work hours and attendance</p>
      </div>

      {/* Check In/Out Card */}
      <Card className="mb-6">
        <div className="flex items-center justify-between">
          <div className="flex items-center space-x-4">
            <div className="bg-primary-100 p-4 rounded-lg">
              <Clock className="w-8 h-8 text-primary-600" />
            </div>
            <div>
              <h2 className="text-xl font-semibold text-gray-900">Today's Attendance</h2>
              <p className="text-sm text-gray-600 mt-1">{formatDate(new Date())}</p>
            </div>
          </div>
          <div className="flex space-x-3">
            {!todayRecord ? (
              <Button onClick={handleCheckIn} leftIcon={<Clock className="w-4 h-4" />}>
                Check In
              </Button>
            ) : !todayRecord.checkOut ? (
              <div className="flex items-center space-x-4">
                <div className="text-right">
                  <p className="text-sm text-gray-600">Checked in at</p>
                  <p className="text-2xl font-bold text-success-600">{todayRecord.checkIn}</p>
                </div>
                <Button onClick={handleCheckOut} variant="error" leftIcon={<Clock className="w-4 h-4" />}>
                  Check Out
                </Button>
              </div>
            ) : (
              <div className="text-right">
                <Badge variant="success">Completed</Badge>
                <p className="text-sm text-gray-600 mt-1">
                  {todayRecord.checkIn} - {todayRecord.checkOut}
                </p>
                <p className="text-xs text-gray-500">{todayRecord.hoursWorked?.toFixed(1)} hours</p>
              </div>
            )}
          </div>
        </div>
      </Card>

      {/* Attendance History */}
      <Card padding={false}>
        <div className="p-6 border-b border-gray-200">
          <h3 className="text-lg font-semibold text-gray-900">Attendance History</h3>
        </div>
        {loading ? (
          <div className="p-8 text-center">
            <div className="animate-spin w-8 h-8 border-4 border-primary-600 border-t-transparent rounded-full mx-auto"></div>
          </div>
        ) : records.length === 0 ? (
          <div className="p-8 text-center text-gray-500">No attendance records yet</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead className="bg-gray-50 border-b border-gray-200">
                <tr>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Date</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Check In</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Check Out</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Hours</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Location</th>
                  <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Status</th>
                </tr>
              </thead>
              <tbody className="bg-white divide-y divide-gray-200">
                {records.map((record) => (
                  <tr key={record.id} className="hover:bg-gray-50">
                    <td className="px-6 py-4 whitespace-nowrap text-sm font-medium text-gray-900">
                      {formatDate(record.date)}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-900">
                      {record.checkIn || '-'}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-900">
                      {record.checkOut || '-'}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-900">
                      {record.hoursWorked?.toFixed(1) || '-'}
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-500">
                      <div className="flex items-center">
                        <MapPin className="w-4 h-4 mr-1" />
                        {record.location || '-'}
                      </div>
                    </td>
                    <td className="px-6 py-4 whitespace-nowrap">
                      <Badge variant={getStatusVariant(record.status)}>{record.status}</Badge>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
};

export default Attendance;
