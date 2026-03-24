import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import java.util.ArrayList;

public class PaymentPage extends Frame implements ActionListener {
    // Login components
    TextField tfUser, tfPass;
    Button btnLogin;
    Label lblMsg;

    // User info
    int userId;
    String username;

    // Payment components
    Choice pendingBookingsChoice;
    TextField tfCard;
    Button btnPay;
    Label lblAmount;

    ArrayList<Integer> bookingIds = new ArrayList<>();
    ArrayList<Double> bookingAmounts = new ArrayList<>();

    // Constructor used when coming from BookingPage (user already logged in)
    public PaymentPage(String username, int userId) {
        super("Payment - " + username);
        this.username = username;
        this.userId = userId;
        setSize(400, 300);
        setLayout(null);
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent we) { dispose(); }
        });
        showPaymentWindow();
    }

    public PaymentPage() {
        super("Payment - Login");
        setSize(350, 220);
        setLayout(null);

        Label l1 = new Label("Username:");
        l1.setBounds(30, 40, 80, 25);
        add(l1);

        tfUser = new TextField();
        tfUser.setBounds(120, 40, 180, 25);
        add(tfUser);

        Label l2 = new Label("Password:");
        l2.setBounds(30, 80, 80, 25);
        add(l2);

        tfPass = new TextField();
        tfPass.setEchoChar('*');
        tfPass.setBounds(120, 80, 180, 25);
        add(tfPass);

        btnLogin = new Button("Login");
        btnLogin.setBounds(120, 130, 120, 30);
        btnLogin.addActionListener(this);
        add(btnLogin);

        lblMsg = new Label("");
        lblMsg.setBounds(30, 170, 300, 20);
        add(lblMsg);

        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent we) {
                dispose();
                System.exit(0);
            }
        });

        setVisible(true);
    }

    // Show payment window after successful login
    private void showPaymentWindow() {
        setSize(400, 300);
        setLayout(null);

        if (tfUser != null) remove(tfUser);
        if (tfPass != null) remove(tfPass);
        if (btnLogin != null) remove(btnLogin);
        if (lblMsg != null) remove(lblMsg);

        Label lblPending = new Label("Select Booking (Pending):");
        lblPending.setBounds(30, 30, 200, 20);
        add(lblPending);

        pendingBookingsChoice = new Choice();
        pendingBookingsChoice.setBounds(30, 60, 300, 25);
        add(pendingBookingsChoice);

        lblAmount = new Label("Amount: ₹0");
        lblAmount.setBounds(30, 100, 200, 20);
        add(lblAmount);

        Label lblCardNum = new Label("Debit/Credit Card:");
        lblCardNum.setBounds(30, 140, 120, 20);
        add(lblCardNum);

        tfCard = new TextField();
        tfCard.setBounds(140, 140, 200, 20);
        add(tfCard);

        btnPay = new Button("Pay Now");
        btnPay.setBounds(140, 180, 100, 30);
        btnPay.addActionListener(this);
        add(btnPay);

        pendingBookingsChoice.addItemListener(e -> updateAmount());

        loadPendingBookings();
        setVisible(true);
        repaint();
    }

    // Load all pending bookings for the logged-in user
    private void loadPendingBookings() {
        bookingIds.clear();
        bookingAmounts.clear();
        pendingBookingsChoice.removeAll();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement pst = con.prepareStatement(
                     "SELECT id, pnr, seats_booked FROM bookings WHERE user_id=? AND payment_status='Pending'")) {

            pst.setInt(1, userId);
            ResultSet rs = pst.executeQuery();

            boolean hasPending = false;
            while (rs.next()) {
                int id = rs.getInt("id");
                String pnr = rs.getString("pnr");
                int seats = rs.getInt("seats_booked");
                double amount = seats * 500; // ₹500 per seat

                bookingIds.add(id);
                bookingAmounts.add(amount);
                pendingBookingsChoice.add(pnr + " - ₹" + amount);
                hasPending = true;
            }

            if (!hasPending) {
                pendingBookingsChoice.add("No pending bookings");
                btnPay.setEnabled(false);
            } else {
                btnPay.setEnabled(true);
                updateAmount();
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    // Update the displayed amount when booking selection changes
    private void updateAmount() {
        int idx = pendingBookingsChoice.getSelectedIndex();
        if (idx >= 0 && idx < bookingAmounts.size()) {
            lblAmount.setText("Amount: ₹" + bookingAmounts.get(idx));
        } else {
            lblAmount.setText("Amount: ₹0");
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (e.getSource() == btnLogin) {
            String user = tfUser.getText().trim();
            String pass = tfPass.getText().trim();

            if (user.isEmpty() || pass.isEmpty()) {
                lblMsg.setText("Enter username & password.");
                return;
            }

            try (Connection con = DBConnection.getConnection();
                 PreparedStatement pst = con.prepareStatement(
                         "SELECT id, username FROM users WHERE username=? AND password=?")) {

                pst.setString(1, user);
                pst.setString(2, pass);
                ResultSet rs = pst.executeQuery();

                if (rs.next()) {
                    userId = rs.getInt("id");
                    username = rs.getString("username");
                    remove(lblMsg);
                    showPaymentWindow();
                } else {
                    lblMsg.setText("Invalid credentials.");
                }

            } catch (Exception ex) {
                ex.printStackTrace();
                lblMsg.setText("DB error: " + ex.getMessage());
            }

        } else if (e.getSource() == btnPay) {
            String card = tfCard.getText().trim();
            if (card.isEmpty() || card.length() < 12) {
                lblAmount.setText("Enter a valid card number");
                return;
            }

            int idx = pendingBookingsChoice.getSelectedIndex();
            if (idx < 0 || idx >= bookingIds.size()) {
                lblAmount.setText("No valid booking selected");
                return;
            }

            int bookingId = bookingIds.get(idx);
            String pnr = pendingBookingsChoice.getItem(idx);
            double amount = bookingAmounts.get(idx);

            try (Connection con = DBConnection.getConnection();
                 PreparedStatement pst = con.prepareStatement(
                         "UPDATE bookings SET payment_status='Paid', amount=? WHERE id=?")) {

                pst.setDouble(1, amount);
                pst.setInt(2, bookingId);
                pst.executeUpdate();

                lblAmount.setText("Payment successful for PNR: " + pnr);
                tfCard.setText("");
                loadPendingBookings(); // Refresh bookings
            } catch (Exception ex) {
                ex.printStackTrace();
                lblAmount.setText("Payment failed: " + ex.getMessage());
            }
        }
    }

    public static void main(String[] args) {
        new PaymentPage();
    }
}
